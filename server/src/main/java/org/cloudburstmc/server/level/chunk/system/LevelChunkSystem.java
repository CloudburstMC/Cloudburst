package org.cloudburstmc.server.level.chunk.system;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import lombok.extern.log4j.Log4j2;
import org.apache.logging.log4j.message.ParameterizedMessage;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.server.level.TickThread;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.provider.LevelProvider;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Loads, generates, lights, ticks and unloads the chunks of one level.
 *
 * <p>Every chunk position wanted at some {@link ChunkStatus} has a {@link ChunkHolder}. Tickets ask for a chunk to be
 * full. A chunk wanted at a status asks its neighbors for the status its next steps need, so one full chunk pulls in
 * the finished, populated and generated rings around it. Steps run on workers through an
 * {@link AreaTaskQueue}, chunk reads and writes run on the provider's I/O pool, and the last step hands the chunk to
 * the tick thread. What the level does in response goes through {@link ChunkSystemHooks}.
 * All holder state changes under one lock, held only for bookkeeping, never while a step runs.
 */
@Log4j2
public class LevelChunkSystem {

    /**
     * How long a chunk nothing wants anymore stays loaded, so a player walking back and forth does not reload it.
     */
    public static final int UNLOAD_DELAY_TICKS = 100;
    /**
     * How long {@link #preloadChunks} keeps chunks loaded after they finish loading.
     */
    public static final int PRELOAD_HOLD_TICKS = 200;
    /**
     * The largest radius {@link #preloadChunks} accepts.
     */
    public static final int MAX_PRELOAD_RADIUS = 16;
    /**
     * How long {@link #close} waits for running steps before saving without them.
     */
    public static final long CLOSE_TIMEOUT_SECONDS = 60;
    /**
     * The fewest due chunks unloaded in one tick. Each unload reads its chunk for saving on the tick thread, so a
     * large release such as leaving a world is spread over several ticks.
     */
    private static final int MIN_UNLOADS_PER_TICK = 32;
    /**
     * One tick unloads up to the unload queue's length divided by this when that is more than
     * {@link #MIN_UNLOADS_PER_TICK}, so a long queue still drains within a few seconds.
     */
    private static final int UNLOAD_SHARE_DIVISOR = 20;

    private static final CompletableFuture<Void> COMPLETED = CompletableFuture.completedFuture(null);

    private final Level level;
    private final GenerationSteps generation;
    private final ChunkSystemHooks hooks;
    private final LevelProvider provider;
    private final AreaTaskQueue tasks;

    /**
     * Guards the holders and every field below that says so.
     */
    private final Object lock = new Object();
    private final ChunkKeyMap<ChunkHolder> holders = new ChunkKeyMap<>();
    /**
     * Holders whose wanted status may have changed, worked through in order by the outermost
     * {@link #updateTarget}. Guarded by the lock.
     */
    private final ArrayDeque<ChunkHolder> targetUpdates = new ArrayDeque<>();
    /**
     * Whether {@link #targetUpdates} is being worked through, so a change made meanwhile only joins the queue.
     * Guarded by the lock.
     */
    private boolean updatingTargets;
    /**
     * Holders nothing wants anymore, in the order their unload delay ends. Guarded by the lock.
     */
    private final ArrayDeque<PendingUnload> unloads = new ArrayDeque<>();
    /**
     * Gives each chunk load and preload its own ticket identifier.
     */
    private final AtomicLong nextRequestId = new AtomicLong();

    /**
     * Full chunks by key. Only touched on the tick thread.
     */
    private final Long2ObjectOpenHashMap<LevelChunk> fullChunks = new Long2ObjectOpenHashMap<>();
    /**
     * Preloaded areas in the order their hold ends. Only touched on the tick thread.
     */
    private final Queue<Preload> preloads = new ArrayDeque<>();
    /**
     * The chunks each plugin holds a ticket for. Only touched on the tick thread.
     */
    private final Map<PluginContainer, LongSet> pluginTickets = new HashMap<>();
    /**
     * Holders whose last step finished on a worker, waiting for the tick thread to make their chunk full.
     */
    private final ConcurrentLinkedQueue<ChunkHolder> readyToPromote = new ConcurrentLinkedQueue<>();
    /**
     * Work handed to the tick thread from other threads, run on the next tick.
     */
    private final ConcurrentLinkedQueue<Runnable> callbacks = new ConcurrentLinkedQueue<>();
    /**
     * The chunk system's tick count. Only {@link #tick} advances it, and any thread may read it.
     */
    private volatile long ticks;
    /**
     * Whether {@link #close} has started, so steps it cancels are not logged as failures.
     */
    private volatile boolean closing;

    /**
     * Captured chunks waiting for a free write.
     */
    private final ConcurrentLinkedQueue<SaveRequest> saveQueue = new ConcurrentLinkedQueue<>();
    /**
     * Chunks being written now, so one chunk never has two writes running at once.
     */
    private final Set<Long> activeSaveChunks = ConcurrentHashMap.newKeySet();
    private final AtomicInteger activeSaves = new AtomicInteger();
    private final int maxActiveSaves;
    /**
     * Saves of unloaded chunks still being written, so a reload reads what they wrote.
     */
    private final ChunkKeyMap<CompletableFuture<?>> unloadSaves = new ChunkKeyMap<>();

    /**
     * @param level          the level the chunks belong to
     * @param generation     generates, populates and finishes the level's new chunks
     * @param hooks          what the level does as chunks light, become full and unload
     * @param provider       reads and writes the level's chunks
     * @param workerExecutor runs chunk decoding, generation, population, finishing and lighting
     * @param workers        how many steps may run at once
     * @param maxActiveSaves how many chunk writes may run at once
     */
    public LevelChunkSystem(Level level, GenerationSteps generation, ChunkSystemHooks hooks, LevelProvider provider, Executor workerExecutor, int workers, int maxActiveSaves) {
        this.level = Preconditions.checkNotNull(level, "level");
        this.generation = Preconditions.checkNotNull(generation, "generation");
        this.hooks = Preconditions.checkNotNull(hooks, "hooks");
        this.provider = Preconditions.checkNotNull(provider, "provider");
        this.tasks = new AreaTaskQueue(workerExecutor, workers);
        this.maxActiveSaves = Math.max(1, maxActiveSaves);
    }

    /**
     * Returns a full chunk without loading it.
     *
     * @return the chunk, or null when it is not full
     */
    public @Nullable LevelChunk getLoadedChunk(long key) {
        if (TickThread.isTickThread()) {
            return this.fullChunks.get(key);
        }

        ChunkHolder holder = this.holders.get(key);
        return holder == null ? null : holder.getChunkAt(ChunkStatus.FULL);
    }

    public @Nullable LevelChunk getLoadedChunk(int x, int z) {
        return this.getLoadedChunk(LevelChunk.key(x, z));
    }

    public boolean isChunkLoaded(long key) {
        return this.getLoadedChunk(key) != null;
    }

    public boolean isChunkLoaded(int x, int z) {
        return this.isChunkLoaded(LevelChunk.key(x, z));
    }

    /**
     * Returns the full chunks.
     */
    @NonNull
    public Set<LevelChunk> getLoadedChunks() {
        if (TickThread.isTickThread()) {
            return ImmutableSet.copyOf(this.fullChunks.values());
        }

        ImmutableSet.Builder<LevelChunk> chunks = ImmutableSet.builder();
        for (ChunkHolder holder : this.holders.values()) {
            LevelChunk chunk = holder.getChunkAt(ChunkStatus.FULL);
            if (chunk != null) {
                chunks.add(chunk);
            }
        }
        return chunks.build();
    }

    public int getLoadedCount() {
        return TickThread.isTickThread() ? this.fullChunks.size() : this.getLoadedChunks().size();
    }

    /**
     * Returns a chunk whose terrain is finished, for lighting, full or not.
     */
    public @Nullable LevelChunk getChunkForLighting(long key) {
        ChunkHolder holder = this.holders.get(key);
        return holder == null ? null : holder.getChunkAt(ChunkStatus.FINISHED);
    }

    /**
     * Returns a full chunk, loading it and waiting for it when needed. On the tick thread the chunk is made full
     * inline once it is lit.
     */
    @NonNull
    public LevelChunk getChunk(int x, int z) {
        LevelChunk loaded = this.getLoadedChunk(x, z);
        if (loaded != null) {
            return loaded;
        }

        if (!TickThread.isTickThread()) {
            return this.getChunkFuture(x, z).join();
        }

        long key = LevelChunk.key(x, z);
        Object identifier = this.nextRequestId.getAndIncrement();
        this.addTicket(key, ChunkTicketType.CHUNK_LOAD, identifier, TaskPriority.BLOCKING);
        try {
            ChunkHolder holder;
            CompletableFuture<LevelChunk> lit;
            synchronized (this.lock) {
                holder = this.holders.get(key);
                lit = holder.future(ChunkStatus.LIT);
            }
            lit.join();
            this.promote(holder);

            LevelChunk chunk = this.fullChunks.get(key);
            if (chunk == null) {
                throw new IllegalStateException("Chunk " + x + ", " + z + " did not become full");
            }
            return chunk;
        } finally {
            this.removeTicket(key, ChunkTicketType.CHUNK_LOAD, identifier);
        }
    }

    /**
     * Loads a chunk until it is full. The future completes on the tick thread, and the chunk is only held until then.
     */
    @NonNull
    public CompletableFuture<LevelChunk> getChunkFuture(int x, int z) {
        long key = LevelChunk.key(x, z);
        LevelChunk loaded = TickThread.isTickThread() ? this.fullChunks.get(key) : null;
        if (loaded != null) {
            return CompletableFuture.completedFuture(loaded);
        }

        Object identifier = this.nextRequestId.getAndIncrement();
        CompletableFuture<LevelChunk> full;
        synchronized (this.lock) {
            this.addTicket(key, ChunkTicketType.CHUNK_LOAD, identifier, ChunkTicketType.CHUNK_LOAD.getPriority());
            full = this.holders.get(key).future(ChunkStatus.FULL);
        }

        CompletableFuture<LevelChunk> result = new CompletableFuture<>();
        full.whenComplete((chunk, failure) -> this.executeOnTick(() -> {
            this.removeTicket(key, ChunkTicketType.CHUNK_LOAD, identifier);
            if (failure != null) {
                result.completeExceptionally(failure);
            } else {
                result.complete(chunk);
            }
        }));
        return result;
    }

    /**
     * Loads every chunk within {@code radius} chunks of a chunk, nearest first, and holds them with a
     * {@link ChunkTicketType#PRELOAD} ticket for {@link #PRELOAD_HOLD_TICKS} ticks after the last one
     * loads. The returned future completes on the tick thread. A failed load completes it exceptionally, and the
     * chunks that did load are held all the same.
     *
     * @param radius radius in chunks, from 0 to {@link #MAX_PRELOAD_RADIUS}
     */
    @NonNull
    public CompletableFuture<Void> preloadChunks(int chunkX, int chunkZ, int radius) {
        Preconditions.checkArgument(radius >= 0 && radius <= MAX_PRELOAD_RADIUS,
                "Preload radius must be between 0 and %s: %s", MAX_PRELOAD_RADIUS, radius);
        Object identifier = this.nextRequestId.getAndIncrement();
        long[] keys = preloadArea(chunkX, chunkZ, radius);
        CompletableFuture<?>[] loads = new CompletableFuture<?>[keys.length];
        synchronized (this.lock) {
            for (int i = 0; i < keys.length; i++) {
                this.addTicket(keys[i], ChunkTicketType.PRELOAD, identifier, ChunkTicketType.PRELOAD.getPriority());
                loads[i] = this.holders.get(keys[i]).future(ChunkStatus.FULL);
            }
        }

        CompletableFuture<Void> result = new CompletableFuture<>();
        CompletableFuture.allOf(loads).whenComplete((_, failure) -> this.executeOnTick(() -> {
            this.preloads.add(new Preload(identifier, keys, this.ticks + PRELOAD_HOLD_TICKS));
            if (failure != null) {
                result.completeExceptionally(failure);
            } else {
                result.complete(null);
            }
        }));
        return result;
    }

    /**
     * Keeps a chunk full while a player views it.
     *
     * @return the chunk once it is full, completed on the tick thread, at once when it already is
     */
    public CompletableFuture<LevelChunk> addPlayerViewTicket(long key, Object identifier) {
        CompletableFuture<LevelChunk> full;
        synchronized (this.lock) {
            this.addTicket(key, ChunkTicketType.PLAYER_VIEW, identifier, ChunkTicketType.PLAYER_VIEW.getPriority());
            full = this.holders.get(key).future(ChunkStatus.FULL);
        }

        if (full.isDone() && TickThread.isTickThread()) {
            return full;
        }

        CompletableFuture<LevelChunk> onTick = new CompletableFuture<>();
        full.whenComplete((chunk, failure) -> this.executeOnTick(() -> {
            if (failure != null) {
                onTick.completeExceptionally(failure);
            } else {
                onTick.complete(chunk);
            }
        }));
        return onTick;
    }

    public void removePlayerViewTicket(long key, Object identifier) {
        this.removeTicket(key, ChunkTicketType.PLAYER_VIEW, identifier);
    }

    /**
     * Keeps a chunk full for a plugin until the plugin removes the ticket. A plugin holds at most one ticket per
     * chunk.
     *
     * @return whether the plugin did not hold a ticket for the chunk before
     */
    public boolean addPluginTicket(long key, PluginContainer plugin) {
        TickThread.ensureTickThread("Adding a plugin chunk ticket");
        Preconditions.checkNotNull(plugin, "plugin");
        if (!this.pluginTickets.computeIfAbsent(plugin, ignored -> new LongOpenHashSet()).add(key)) {
            return false;
        }

        this.addTicket(key, ChunkTicketType.PLUGIN, plugin, ChunkTicketType.PLUGIN.getPriority());
        return true;
    }

    /**
     * Removes a plugin's ticket for a chunk.
     *
     * @return whether the plugin held a ticket for the chunk
     */
    public boolean removePluginTicket(long key, PluginContainer plugin) {
        TickThread.ensureTickThread("Removing a plugin chunk ticket");
        LongSet keys = this.pluginTickets.get(plugin);
        if (keys == null || !keys.remove(key)) {
            return false;
        }

        if (keys.isEmpty()) {
            this.pluginTickets.remove(plugin);
        }
        this.removeTicket(key, ChunkTicketType.PLUGIN, plugin);
        return true;
    }

    /**
     * Removes every chunk ticket a plugin holds.
     */
    public void removePluginTickets(PluginContainer plugin) {
        TickThread.ensureTickThread("Removing plugin chunk tickets");
        LongSet keys = this.pluginTickets.remove(plugin);
        if (keys != null) {
            for (long key : keys) {
                this.removeTicket(key, ChunkTicketType.PLUGIN, plugin);
            }
        }
    }

    /**
     * Returns the plugins holding a ticket for a chunk.
     */
    public Set<PluginContainer> getPluginTickets(long key) {
        TickThread.ensureTickThread("Reading plugin chunk tickets");
        Set<PluginContainer> plugins = new HashSet<>();
        this.pluginTickets.forEach((plugin, keys) -> {
            if (keys.contains(key)) {
                plugins.add(plugin);
            }
        });
        return Collections.unmodifiableSet(plugins);
    }

    /**
     * Returns a copy of the chunk keys each plugin holds a ticket for.
     */
    public Map<PluginContainer, LongSet> getPluginTickets() {
        TickThread.ensureTickThread("Reading plugin chunk tickets");
        Map<PluginContainer, LongSet> tickets = new HashMap<>();
        this.pluginTickets.forEach((plugin, keys) -> tickets.put(plugin, new LongOpenHashSet(keys)));
        return tickets;
    }

    /**
     * Adds a ticket asking for the chunk to be full. Equal tickets are counted and need as many removals.
     */
    public void addTicket(long key, ChunkTicketType type, Object identifier, TaskPriority priority) {
        synchronized (this.lock) {
            ChunkHolder holder = this.holderFor(key);
            holder.addTicket(type, identifier);
            this.request(holder, ChunkStatus.FULL, priority);
        }
    }

    /**
     * Removes one count of a ticket. A missing ticket is ignored.
     */
    public void removeTicket(long key, ChunkTicketType type, Object identifier) {
        synchronized (this.lock) {
            ChunkHolder holder = this.holders.get(key);
            if (holder != null && holder.removeTicket(type, identifier)) {
                this.release(holder, ChunkStatus.FULL);
            }
        }
    }

    /**
     * Runs a task on the tick thread during the next chunk tick.
     */
    public void executeOnTick(Runnable task) {
        this.callbacks.add(task);
    }

    /**
     * Runs work on the chunk workers claiming the chunks within {@code radius} of a chunk, so it never runs alongside
     * another step or task touching them.
     *
     * @return completion of the work, failing when it throws or the queue is closed
     */
    public CompletableFuture<Void> submitAreaTask(int chunkX, int chunkZ, int radius, TaskPriority priority, Runnable work) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        this.tasks.submit(chunkX, chunkZ, radius, priority, () -> {
            work.run();
            done.complete(null);
        }, done::completeExceptionally);
        return done;
    }

    /**
     * Runs queued tick-thread callbacks and makes lit chunks full.
     */
    public void promoteReadyChunks() {
        TickThread.ensureTickThread("Promoting chunks");
        this.runCallbacks();
        ChunkHolder holder;
        while ((holder = this.readyToPromote.poll()) != null) {
            this.promote(holder);
        }
        this.runCallbacks();
    }

    /**
     * Runs once per server tick. Promotes chunks, releases ended preloads and unloads chunks whose unload delay has
     * passed.
     */
    @SuppressWarnings("NonAtomicOperationOnVolatileField")
    public void tick() {
        TickThread.ensureTickThread("Ticking chunks");
        this.ticks++;
        this.promoteReadyChunks();
        this.releaseEndedPreloads();
        this.unloadDueChunks();
    }

    /**
     * Saves every full chunk that changed since its last save. Chunks still generating belong to workers and are
     * saved when they unload or the chunk system closes.
     */
    public CompletableFuture<Void> saveChunks() {
        TickThread.ensureTickThread("Saving chunks");
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (LevelChunk chunk : this.fullChunks.values()) {
            futures.add(this.saveChunk(chunk));
        }
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    /**
     * Saves the chunk if it changed since its last save. The chunk is copied right away on the calling thread, which
     * must own it, then encoded on a worker and written on the I/O pool.
     *
     * @return a future completed once the chunk is written, on no particular thread
     */
    public CompletableFuture<Void> saveChunk(LevelChunk chunk) {
        Preconditions.checkNotNull(chunk, "chunk");
        Preconditions.checkArgument(chunk.getLevel() == this.level, "Chunk is not from this level");
        if (!chunk.isDirty()) {
            return COMPLETED;
        }

        LevelProvider.ChunkSave save;
        try {
            save = this.provider.captureChunk(chunk);
        } catch (RuntimeException exception) {
            log.warn("Unable to save chunk", exception);
            return CompletableFuture.failedFuture(exception);
        }

        if (save == null) {
            return COMPLETED;
        }

        CompletableFuture<Void> future = new CompletableFuture<>();
        this.saveQueue.add(new SaveRequest(chunk.getKey(), save, future));
        this.drainSaveQueue();
        return future;
    }

    /**
     * Stops the chunk system for shutdown. Steps that have not started are canceled, running steps get up to
     * {@link #CLOSE_TIMEOUT_SECONDS} to finish, and every changed chunk still on its way to full is saved at the step
     * it reached. Returns once those chunks and the chunks saved on unload are written. Full chunks stay loaded for
     * the level's last {@link #saveChunks}.
     */
    public void close() {
        TickThread.ensureTickThread("Closing the chunk system");
        this.closing = true;
        boolean stopped = this.awaitStop(this.tasks.close());

        List<CompletableFuture<?>> writes = new ArrayList<>(this.unloadSaves.values());
        for (ChunkHolder holder : this.holders.values()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk != null && this.isSavedOnClose(holder, stopped)) {
                writes.add(this.saveChunk(chunk));
            }
        }

        try {
            CompletableFuture.allOf(writes.toArray(new CompletableFuture[0])).join();
        } catch (CompletionException failure) {
            log.warn("Unable to save every chunk of world '{}' on close", this.level.getId(), failure.getCause());
        }
    }

    private boolean awaitStop(CompletableFuture<Void> stop) {
        try {
            stop.get(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return true;
        } catch (TimeoutException timeout) {
            log.warn("Chunk steps of world '{}' were still running after {} seconds, closing without them",
                    this.level.getId(), CLOSE_TIMEOUT_SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException failure) {
            log.warn("Unable to stop the chunk steps of world '{}'", this.level.getId(), failure.getCause());
        }
        return false;
    }

    /**
     * Returns whether a holder's chunk is saved on close: it is generated, not full and not owned by a step still
     * running, and it did not fail for any reason but the close itself.
     */
    private boolean isSavedOnClose(ChunkHolder holder, boolean stopped) {
        if (holder.isRemoved() || holder.getStatus() == ChunkStatus.FULL || !holder.getStatus().isAtLeast(ChunkStatus.GENERATED)) {
            return false;
        }
        if (!stopped && holder.getTask() != null) {
            return false;
        }
        return holder.getFailure() == null || isClosedOut(holder.getFailure());
    }

    private ChunkHolder holderFor(long key) {
        ChunkHolder holder = this.holders.get(key);
        if (holder == null) {
            holder = new ChunkHolder(key);
            this.holders.put(key, holder);
        }
        return holder;
    }

    private void request(ChunkHolder holder, ChunkStatus status, TaskPriority priority) {
        holder.addRequest(status);
        this.raisePriority(holder, priority);
        this.updateTarget(holder);
    }

    private void release(ChunkHolder holder, ChunkStatus status) {
        holder.removeRequest(status);
        this.updateTarget(holder);
    }

    private void raisePriority(ChunkHolder holder, TaskPriority priority) {
        if (!priority.isMoreUrgentThan(holder.getPriority())) {
            return;
        }

        holder.setPriority(priority);
        AreaTaskQueue.Task task = holder.getTask();
        if (task != null) {
            task.raisePriority(priority);
        }

        if (holder.getHeldNeighbours() != null) {
            this.forNeighbours(holder, neighbour -> this.raisePriority(neighbour, priority));
        }
    }

    /**
     * Updates the holder's target, and the targets of its neighbors whose holds change with it. An update asked for
     * while another runs waits in the queue, so a holder changes its holds on all its neighbors before any of them
     * reacts.
     */
    private void updateTarget(ChunkHolder holder) {
        this.targetUpdates.add(holder);
        if (this.updatingTargets) {
            return;
        }

        this.updatingTargets = true;
        try {
            ChunkHolder next;
            while ((next = this.targetUpdates.poll()) != null) {
                this.applyTarget(next);
            }
        } finally {
            this.updatingTargets = false;
        }
    }

    /**
     * Sets the holder's target to the status its requests now want and updates its neighbor holds, then queues it
     * for unloading or starts its next step.
     */
    private void applyTarget(ChunkHolder holder) {
        ChunkStatus target = holder.requestedStatus();
        if (target != holder.getTarget()) {
            holder.setTarget(target);
            if (target == ChunkStatus.NONE) {
                holder.setPriority(TaskPriority.LOW);
            }
        }
        this.updateNeighbourHolds(holder);

        if (target == ChunkStatus.NONE) {
            this.queueUnload(holder);
        } else {
            holder.setUnloadDueTick(-1);
            this.advance(holder);
        }
    }

    /**
     * Asks the neighbors for the status the holder's target needs, releasing what it no longer needs once no step
     * of the holder is running. Only {@link #applyTarget} calls this, so the holds of one holder are never changed
     * while a change to them is still going through its neighbors.
     */
    private void updateNeighbourHolds(ChunkHolder holder) {
        ChunkStatus wanted = holder.getTarget().heldNeighbourStatus();
        ChunkStatus held = holder.getHeldNeighbours();
        if (wanted == held) {
            return;
        }

        boolean lowering = held != null && (wanted == null || !wanted.isAtLeast(held));
        if (lowering && holder.isWorking()) {
            return;
        }

        holder.setHeldNeighbours(wanted);
        this.forNeighbours(holder, neighbour -> {
            if (wanted != null) {
                this.request(neighbour, wanted, holder.getPriority());
            }
            if (held != null) {
                this.release(neighbour, held);
            }
        });
    }

    /**
     * Starts the holder's next step when it is wanted and everything it needs is ready.
     */
    private void advance(ChunkHolder holder) {
        if (holder.isWorking() || holder.isRemoved() || holder.isFailed()) {
            return;
        }

        ChunkStatus status = holder.getStatus();
        if (status.isAtLeast(holder.getTarget())) {
            return;
        }

        ChunkStatus next = status.next();
        ChunkHolder failedNeighbour = this.failedNeighbour(holder, next);
        if (failedNeighbour != null) {
            this.stepFailed(holder, next, new NeighbourFailedException(failedNeighbour.getX(), failedNeighbour.getZ(),
                    failedNeighbour.getFailure()));
            return;
        }

        if (!this.neighboursReady(holder, next)) {
            return;
        }

        holder.setWorking(true);
        switch (next) {
            case LOADED -> this.load(holder);
            case GENERATED -> this.submitStep(holder, next, () -> this.generation.generate(this.chunkOf(holder)));
            case POPULATED -> this.submitStep(holder, next, () -> {
                this.generation.populate(this.chunkOf(holder), this.region(holder));
                holder.setPopulationEventPending(true);
            });
            case FINISHED -> this.submitStep(holder, next, () -> this.generation.finish(this.chunkOf(holder), this.region(holder)));
            case LIT -> this.submitStep(holder, next, () -> this.hooks.lightChunk(this.chunkOf(holder)));
            case FULL -> this.readyToPromote.add(holder);
            default -> throw new IllegalStateException("No step reaches " + next);
        }
    }

    private boolean neighboursReady(ChunkHolder holder, ChunkStatus step) {
        ChunkStatus required = step.neighbourRequirement();
        if (required == null) {
            return true;
        }

        int radius = step.getNeighbourRadius();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }

                ChunkHolder neighbour = this.holders.get(LevelChunk.key(holder.getX() + dx, holder.getZ() + dz));
                if (neighbour == null || !neighbour.getStatus().isAtLeast(required)) {
                    return false;
                }
            }
        }
        return true;
    }

    private @Nullable ChunkHolder failedNeighbour(ChunkHolder holder, ChunkStatus step) {
        if (step.neighbourRequirement() == null) {
            return null;
        }

        int radius = step.getNeighbourRadius();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                ChunkHolder neighbour = this.holders.get(LevelChunk.key(holder.getX() + dx, holder.getZ() + dz));
                if (neighbour != null && neighbour != holder && neighbour.isFailed()) {
                    return neighbour;
                }
            }
        }
        return null;
    }

    /**
     * Loads the chunk once any save left by its last unload is written.
     */
    private void load(ChunkHolder holder) {
        CompletableFuture<?> pendingSave = this.unloadSaves.get(holder.getKey());
        if (pendingSave != null && !pendingSave.isDone()) {
            pendingSave.whenComplete((_, _) -> {
                synchronized (this.lock) {
                    this.submitLoad(holder);
                }
            });
            return;
        }

        this.submitLoad(holder);
    }

    /**
     * Reads the chunk's records on the provider's I/O pool, then decodes them on a worker.
     */
    private void submitLoad(ChunkHolder holder) {
        CompletableFuture<LevelProvider.@Nullable StoredChunk> read;
        try {
            read = this.provider.readChunk(holder.getX(), holder.getZ());
        } catch (RuntimeException failure) {
            read = CompletableFuture.failedFuture(failure);
        }

        read.whenComplete((stored, failure) -> {
            if (failure != null) {
                this.stepFailed(holder, ChunkStatus.LOADED, failure);
                return;
            }

            synchronized (this.lock) {
                AreaTaskQueue.Task task = this.tasks.submit(holder.getX(), holder.getZ(), AreaTaskQueue.NO_CLAIM,
                        holder.getPriority(), () -> {
                            LevelChunk chunk = this.decodeChunk(holder, stored);
                            holder.setChunk(chunk);
                            this.stepDone(holder, ChunkStatus.fromStored(chunk.getGenerationStatus()));
                        },
                        decodeFailure -> this.stepFailed(holder, ChunkStatus.LOADED, decodeFailure));
                holder.setTask(task);
            }
        });
    }

    /**
     * Decodes the stored chunk, or creates an empty one, and records which events its promotion fires.
     */
    private LevelChunk decodeChunk(ChunkHolder holder, LevelProvider.@Nullable StoredChunk stored) {
        if (stored == null) {
            holder.markNewChunk();
            return new LevelChunk(holder.getX(), holder.getZ(), this.level);
        }

        LevelChunkBuilder builder = new LevelChunkBuilder(holder.getX(), holder.getZ(), this.level);
        LevelChunk chunk = this.provider.decodeChunk(stored, builder);

        if (!chunk.isFinished()) {
            holder.markNewChunk();
            holder.setPopulationEventPending(chunk.isPopulated());
        }

        return chunk;
    }

    private void submitStep(ChunkHolder holder, ChunkStatus step, Runnable work) {
        AreaTaskQueue.Task task = this.tasks.submit(holder.getX(), holder.getZ(), step.getWriteRadius(), holder.getPriority(),
                () -> {
                    work.run();
                    this.stepDone(holder, step);
                },
                failure -> this.stepFailed(holder, step, failure));
        holder.setTask(task);
    }

    private void stepDone(ChunkHolder holder, ChunkStatus reached) {
        List<CompletableFuture<LevelChunk>> completed;
        LevelChunk chunk;
        synchronized (this.lock) {
            holder.setTask(null);
            holder.setWorking(false);
            completed = holder.reach(reached);
            chunk = holder.getChunk();
            this.updateTarget(holder);
            this.forNeighbours(holder, this::advance);
        }

        completed.forEach(future -> future.complete(chunk));
    }

    private void stepFailed(ChunkHolder holder, ChunkStatus step, Throwable failure) {
        Throwable cause = failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
        if (cause instanceof NeighbourFailedException neighbour) {
            log.debug("Unable to reach {} for chunk ({}, {}) in world '{}': neighbour ({}, {}) failed", step,
                    holder.getX(), holder.getZ(), this.level.getId(), neighbour.getNeighbourX(), neighbour.getNeighbourZ());
        } else if (!this.closing || !isClosedOut(cause)) {
            log.warn(new ParameterizedMessage("Unable to reach {} for chunk ({}, {}) in world '{}'", step, holder.getX(),
                    holder.getZ(), this.level.getId()), cause);
        }
        List<CompletableFuture<LevelChunk>> failed;
        synchronized (this.lock) {
            holder.setTask(null);
            failed = holder.fail(cause);
            this.updateTarget(holder);
            // Neighbors waiting for this chunk would wait forever, so they fail now as well.
            this.forNeighbours(holder, this::advance);
        }

        failed.forEach(future -> future.completeExceptionally(cause));
    }

    private void forNeighbours(ChunkHolder holder, Consumer<ChunkHolder> action) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }

                long key = LevelChunk.key(holder.getX() + dx, holder.getZ() + dz);
                ChunkHolder neighbour = holder.getHeldNeighbours() != null ? this.holderFor(key) : this.holders.get(key);
                if (neighbour != null) {
                    action.accept(neighbour);
                }
            }
        }
    }

    private LevelChunk chunkOf(ChunkHolder holder) {
        LevelChunk chunk = holder.getChunk();
        if (chunk == null) {
            throw new IllegalStateException("Chunk " + holder.getX() + ", " + holder.getZ() + " is not loaded");
        }
        return chunk;
    }

    /**
     * Collects the chunk and its eight neighbors, which the running step owns.
     */
    private LevelChunk[] region(ChunkHolder holder) {
        LevelChunk[] region = new LevelChunk[9];
        int index = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkHolder member = this.holders.get(LevelChunk.key(holder.getX() + dx, holder.getZ() + dz));
                region[index++] = this.chunkOf(Preconditions.checkNotNull(member, "Missing region chunk"));
            }
        }
        return region;
    }

    private void promote(ChunkHolder holder) {
        LevelChunk chunk;
        synchronized (this.lock) {
            if (holder.isRemoved() || holder.getStatus() != ChunkStatus.LIT) {
                holder.setWorking(false);
                return;
            }

            if (holder.getTarget() != ChunkStatus.FULL) {
                holder.setWorking(false);
                this.updateTarget(holder);
                return;
            }

            chunk = this.chunkOf(holder);
            this.fullChunks.put(holder.getKey(), chunk);
        }

        try {
            chunk.markFull();
            boolean populated = holder.isPopulationEventPending();
            holder.setPopulationEventPending(false);
            this.hooks.chunkFull(chunk, holder.isNewChunk(), populated);
        } finally {
            this.stepDone(holder, ChunkStatus.FULL);
        }
    }

    /**
     * Starts the chunk's unload delay unless it is already waiting to unload.
     */
    private void queueUnload(ChunkHolder holder) {
        if (holder.getUnloadDueTick() >= 0 || holder.isRemoved()) {
            return;
        }

        long dueTick = this.ticks + UNLOAD_DELAY_TICKS;
        holder.setUnloadDueTick(dueTick);
        this.unloads.add(new PendingUnload(holder, dueTick));
    }

    /**
     * Unloads chunks whose unload delay has passed, up to the larger of {@link #MIN_UNLOADS_PER_TICK} and a
     * {@link #UNLOAD_SHARE_DIVISOR}th of the queue. The rest wait for the next tick. Entries of chunks that were
     * wanted again since they were queued are dropped.
     */
    private void unloadDueChunks() {
        int budget;
        synchronized (this.lock) {
            budget = Math.max(MIN_UNLOADS_PER_TICK, this.unloads.size() / UNLOAD_SHARE_DIVISOR);
        }

        while (budget > 0) {
            ChunkHolder holder;
            synchronized (this.lock) {
                PendingUnload next = this.unloads.peek();
                if (next == null || next.dueTick() > this.ticks) {
                    return;
                }

                this.unloads.poll();
                holder = next.holder();
                if (holder.getUnloadDueTick() != next.dueTick()) {
                    continue;
                }

                holder.setUnloadDueTick(-1);
                if (holder.isRemoved() || this.isInUse(holder)) {
                    continue;
                }
            }

            this.unload(holder);
            budget--;
        }
    }

    /**
     * Returns whether the chunk is wanted again or has work running, so it must stay loaded.
     */
    private boolean isInUse(ChunkHolder holder) {
        return holder.isWorking() || holder.getTarget() != ChunkStatus.NONE || holder.getHeldNeighbours() != null;
    }

    /**
     * Saves the chunk and removes it with its entities and block entities at once, leaving only the write to finish
     * later. A reload of the chunk waits for that write.
     */
    private void unload(ChunkHolder holder) {
        LevelChunk chunk = holder.getChunk();
        boolean full = holder.getStatus() == ChunkStatus.FULL;
        boolean save = true;
        if (full && chunk != null) {
            save = this.hooks.chunkUnloading(chunk);
        }

        synchronized (this.lock) {
            if (holder.isRemoved() || this.isInUse(holder)) {
                return;
            }

            holder.markRemoved();
            this.holders.remove(holder.getKey(), holder);
            if (full) {
                this.fullChunks.remove(holder.getKey());
            }
        }

        if (chunk == null) {
            return;
        }

        long key = holder.getKey();
        CompletableFuture<?> saved = save && !holder.isFailed() && chunk.isGenerated() ? this.saveChunk(chunk) : COMPLETED;
        if (!saved.isDone()) {
            this.unloadSaves.put(key, saved);
        }

        chunk.unload();
        if (full) {
            this.hooks.chunkUnloaded(chunk);
        }

        saved.whenComplete((_, _) -> this.executeOnTick(() -> {
            this.unloadSaves.remove(key, saved);
            if (!this.holders.containsKey(key)) {
                this.hooks.chunkDiscarded(key);
            }
        }));
    }

    private void releaseEndedPreloads() {
        Preload preload;
        while ((preload = this.preloads.peek()) != null && preload.releaseAt() <= this.ticks) {
            this.preloads.poll();
            for (long key : preload.keys()) {
                this.removeTicket(key, ChunkTicketType.PRELOAD, preload.identifier());
            }
        }
    }

    private void drainSaveQueue() {
        int remaining = this.saveQueue.size();
        while (remaining-- > 0) {
            int active = this.activeSaves.get();
            if (active >= this.maxActiveSaves) {
                return;
            }

            SaveRequest request = this.saveQueue.poll();
            if (request == null) {
                return;
            }

            long key = request.chunkKey();
            if (!this.activeSaveChunks.add(key)) {
                this.saveQueue.add(request);
                continue;
            }

            if (!this.activeSaves.compareAndSet(active, active + 1)) {
                this.activeSaveChunks.remove(key);
                this.saveQueue.add(request);
                continue;
            }

            this.provider.writeChunk(request.save()).whenComplete((_, failure) -> {
                try {
                    if (failure != null) {
                        log.warn("Unable to save chunk", failure);
                        request.future().completeExceptionally(failure);
                    } else {
                        request.future().complete(null);
                    }
                } finally {
                    this.activeSaveChunks.remove(key);
                    this.activeSaves.decrementAndGet();
                    this.drainSaveQueue();
                }
            });
        }
    }

    private void runCallbacks() {
        Runnable callback;
        while ((callback = this.callbacks.poll()) != null) {
            try {
                callback.run();
            } catch (Throwable failure) {
                log.error("Failed to run chunk callback", failure);
            }
        }
    }

    /**
     * Returns whether a failure came from the task queue refusing work because it closed.
     */
    private static boolean isClosedOut(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof RejectedExecutionException) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the chunks within {@code radius} of a chunk, nearest first.
     */
    private static long[] preloadArea(int chunkX, int chunkZ, int radius) {
        List<int[]> offsets = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    offsets.add(new int[]{dx, dz});
                }
            }
        }
        offsets.sort(Comparator.comparingInt(offset -> offset[0] * offset[0] + offset[1] * offset[1]));
        long[] keys = new long[offsets.size()];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = LevelChunk.key(chunkX + offsets.get(i)[0], chunkZ + offsets.get(i)[1]);
        }
        return keys;
    }

    private record PendingUnload(ChunkHolder holder, long dueTick) {
    }

    private record Preload(Object identifier, long[] keys, long releaseAt) {
    }

    private record SaveRequest(long chunkKey, LevelProvider.ChunkSave save, CompletableFuture<Void> future) {
    }
}
