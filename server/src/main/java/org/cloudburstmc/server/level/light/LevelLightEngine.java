package org.cloudburstmc.server.level.light;

import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.longs.*;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.server.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.LongFunction;

/**
 * Lights the chunks of one level.
 *
 * <p>Every light task works around one chunk and runs as an area task owning the chunks it reads and writes, so tasks
 * far enough apart run at the same time. A chunk is lit in one go by {@link #lightChunk} when the chunk system reaches
 * its lit step. Light travels at most 15 blocks, and so does a repair to the edge of stored light, so lighting owns the
 * chunks within {@link #LIGHT_RADIUS}. Block changes are merged per chunk until that chunk's update task starts. An
 * update can remove light, and the cells it darkens are refilled from light up to one more chunk away, so updates own
 * the chunks within {@link #UPDATE_RADIUS}. Light spreads only into chunks whose terrain is finished.
 */
public class LevelLightEngine implements AutoCloseable {

    /**
     * How far from its chunk {@link #lightChunk} reads and writes light.
     */
    public static final int LIGHT_RADIUS = 1;
    /**
     * How far from its chunk an update after block changes reads and writes light.
     */
    public static final int UPDATE_RADIUS = 2;

    private final int minHeight;
    private final int maxHeight;
    private final boolean skyLight;
    private final LongFunction<LevelChunk> chunks;
    private final AreaExecutor executor;
    private final ThreadLocal<Worker> workers;
    private final Object lock = new Object();
    /**
     * Block changes per chunk whose update task has not started yet.
     */
    private final Long2ObjectMap<PendingUpdate> pending = new Long2ObjectOpenHashMap<>();
    private int running;
    private boolean closed;
    private @Nullable Throwable failure;

    /**
     * @param registry  the block registry
     * @param minHeight the lowest lit y
     * @param maxHeight one past the highest lit y
     * @param skyLight  whether the level has skylight
     * @param chunks    thread-safe lookup of chunks whose terrain is finished, returning null for any other
     * @param executor  runs area tasks
     */
    public LevelLightEngine(BlockRegistry registry, int minHeight, int maxHeight, boolean skyLight, LongFunction<LevelChunk> chunks, AreaExecutor executor) {
        Preconditions.checkArgument(minHeight < maxHeight, "minHeight must be below maxHeight");
        Objects.requireNonNull(registry, "registry");
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.skyLight = skyLight;
        this.chunks = Objects.requireNonNull(chunks, "chunks");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.workers = ThreadLocal.withInitial(() -> new Worker(registry));
    }

    /**
     * Lights a chunk, pulling in light from lit neighbors and spreading its own into them. A chunk read with stored
     * light only has its edges checked against the neighbors, and any other chunk is lit from scratch. Runs on the
     * calling thread, which must hold an area claim of {@link #LIGHT_RADIUS} around the chunk.
     */
    public void lightChunk(int chunkX, int chunkZ) {
        Worker worker = this.workers.get();
        LightArea area = this.around(chunkX, chunkZ, LIGHT_RADIUS);
        LevelChunk chunk = Objects.requireNonNull(area.chunk(chunkX, chunkZ), "lit chunk");
        beginWrites(area);

        try {
            Task task = worker.begin(area, this.minHeight, this.maxHeight);
            if (chunk.getLight().getStatus() == ChunkLight.Status.STORED) {
                worker.blockQueue.checkChunkEdges(task.block(), area, chunkX, chunkZ);
                if (this.skyLight) {
                    worker.skyQueue.checkChunkEdges(task.sky(), area, chunkX, chunkZ);
                }
            } else {
                BlockLightEngine.initialize(task.block(), chunkX, chunkZ, worker.blockQueue);
                if (this.skyLight) {
                    SkyLightEngine.initialize(task.sky(), chunkX, chunkZ);
                    SkyLightEngine.spread(task.sky(), chunkX, chunkZ, worker.skyQueue);
                }
            }

            worker.propagate(task, this.skyLight);
            chunk.getLight().markLit();
            chunk.markUnsaved();
        } catch (Throwable failure) {
            this.workers.remove();
            throw failure;
        } finally {
            endWrites(area);
        }
    }

    /**
     * Relights around changed blocks.
     *
     * @param positions positions packed by {@link LightPositions#pack}
     * @return completion of every update the positions were merged into
     */
    public CompletableFuture<Void> blocksChanged(LongCollection positions) {
        Long2ObjectMap<LongOpenHashSet> byChunk = new Long2ObjectOpenHashMap<>();
        LongIterator iterator = positions.iterator();
        while (iterator.hasNext()) {
            long position = iterator.nextLong();
            long key = LevelChunk.key(LightPositions.x(position) >> 4, LightPositions.z(position) >> 4);
            byChunk.computeIfAbsent(key, ignored -> new LongOpenHashSet()).add(position);
        }

        List<CompletableFuture<Void>> updates = new ArrayList<>(byChunk.size());
        List<Long> started = new ArrayList<>();
        synchronized (this.lock) {
            if (this.closed) {
                return CompletableFuture.failedFuture(this.closedCause());
            }

            for (Long2ObjectMap.Entry<LongOpenHashSet> entry : byChunk.long2ObjectEntrySet()) {
                PendingUpdate update = this.pending.get(entry.getLongKey());
                if (update == null) {
                    update = new PendingUpdate();
                    this.pending.put(entry.getLongKey(), update);
                    started.add(entry.getLongKey());
                    this.running++;
                }

                update.positions.addAll(entry.getValue());
                updates.add(update.done);
            }
        }

        for (long key : started) {
            this.submit(LevelChunk.fromKeyX(key), LevelChunk.fromKeyZ(key), () -> this.runUpdate(key));
        }

        return CompletableFuture.allOf(updates.toArray(new CompletableFuture[0]));
    }

    /**
     * Returns whether no light task is waiting or running.
     */
    public boolean isIdle() {
        synchronized (this.lock) {
            return this.running == 0;
        }
    }

    /**
     * Checks whether lighting stopped because a task failed.
     *
     * @throws CompletionException if a light task failed
     */
    public void checkFailure() {
        synchronized (this.lock) {
            if (this.failure != null) {
                throw new CompletionException("Level lighting failed", this.failure);
            }
        }
    }

    /**
     * Fails waiting updates and refuses new ones. Running tasks finish.
     */
    @Override
    public void close() {
        this.stop(new CancellationException("Level lighting is closed"), false);
    }

    private void submit(int chunkX, int chunkZ, Runnable work) {
        CompletableFuture<Void> task;
        try {
            task = this.executor.submit(chunkX, chunkZ, UPDATE_RADIUS, work);
        } catch (Throwable failure) {
            task = CompletableFuture.failedFuture(failure);
        }

        task.whenComplete((ignored, failure) -> {
            synchronized (this.lock) {
                this.running--;
            }

            if (failure != null) {
                this.stop(failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure, true);
            }
        });
    }

    private void runUpdate(long key) {
        PendingUpdate update;
        synchronized (this.lock) {
            update = this.pending.remove(key);
        }

        if (update == null) {
            return;
        }

        Worker worker = this.workers.get();
        LightArea area = null;
        try {
            area = this.around(LevelChunk.fromKeyX(key), LevelChunk.fromKeyZ(key), UPDATE_RADIUS);
            beginWrites(area);
            Task task = worker.begin(area, this.minHeight, this.maxHeight);
            LongIterator positions = update.positions.iterator();
            while (positions.hasNext()) {
                long position = positions.nextLong();
                worker.blockQueue.invalidate(task.block(), position);
                if (this.skyLight) {
                    worker.skyQueue.invalidate(task.sky(), position);
                }
            }

            worker.propagate(task, this.skyLight);
            update.done.complete(null);
        } catch (Throwable failure) {
            this.workers.remove();
            update.done.completeExceptionally(failure);
            throw failure;
        } finally {
            if (area != null) {
                endWrites(area);
            }
        }
    }

    /**
     * Returns the chunks a task around a chunk may use: those within {@code radius} whose terrain is finished.
     */
    private LightArea around(int chunkX, int chunkZ, int radius) {
        return LightArea.around(chunkX, chunkZ, radius, this.chunks);
    }

    /**
     * Tells every chunk of a task's area that the task may write its light, so a save copying it can tell.
     */
    private static void beginWrites(LightArea area) {
        for (LevelChunk chunk : area.chunks()) {
            if (chunk != null) {
                chunk.getLight().beginWrite();
            }
        }
    }

    private static void endWrites(LightArea area) {
        for (LevelChunk chunk : area.chunks()) {
            if (chunk != null) {
                chunk.getLight().endWrite();
            }
        }
    }

    private Throwable closedCause() {
        return this.failure != null ? this.failure : new CancellationException("Level lighting is closed");
    }

    private void stop(Throwable cause, boolean failed) {
        List<PendingUpdate> dropped;
        synchronized (this.lock) {
            if (this.closed) {
                return;
            }

            this.closed = true;
            if (failed) {
                this.failure = cause;
            }
            dropped = new ArrayList<>(this.pending.values());
            this.pending.clear();
        }

        dropped.forEach(update -> update.done.completeExceptionally(cause));
    }

    /**
     * Runs area tasks for the engine.
     */
    @FunctionalInterface
    public interface AreaExecutor {

        /**
         * Runs work that claims the chunks within {@code radius} of a chunk.
         *
         * @return completion of the work, failing when it throws or is refused
         */
        CompletableFuture<Void> submit(int chunkX, int chunkZ, int radius, Runnable work);
    }

    private static class PendingUpdate {
        private final LongOpenHashSet positions = new LongOpenHashSet();
        private final CompletableFuture<Void> done = new CompletableFuture<>();
    }

    /**
     * The per-thread state light tasks reuse: the block-state cache and the two channels' queues, which are empty
     * between tasks. It holds nothing of the level, so a pool thread keeping it does not keep the level.
     */
    private static class Worker {
        private final LightStateCache states;
        private final LightPropagation blockQueue = new LightPropagation(LightChannel.BLOCK);
        private final LightPropagation skyQueue = new LightPropagation(LightChannel.SKY);

        private Worker(BlockRegistry registry) {
            this.states = new LightStateCache(registry);
        }

        private Task begin(LightArea area, int minHeight, int maxHeight) {
            return new Task(
                    new ChunkLightAccess(LightChannel.BLOCK, minHeight, maxHeight, this.states, area),
                    new ChunkLightAccess(LightChannel.SKY, minHeight, maxHeight, this.states, area)
            );
        }

        private void propagate(Task task, boolean skyLight) {
            this.blockQueue.drain(task.block());
            if (skyLight) {
                this.skyQueue.drain(task.sky());
            }
        }
    }

    private record Task(ChunkLightAccess block, ChunkLightAccess sky) {
    }
}
