package org.cloudburstmc.server.level.chunk.system;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.level.DimensionHeight;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.generator.Generator;
import org.cloudburstmc.server.level.provider.LevelProvider;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.TestLevels;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongPredicate;

import static org.junit.jupiter.api.Assertions.*;

class LevelChunkSystemTest {

    private final Level level = TestLevels.level(DimensionHeight.OVERWORLD.getMinHeight(),
            DimensionHeight.OVERWORLD.getMaxHeight(), Map.of("getId", "test"));
    private final ManualExecutor executor = new ManualExecutor();
    private final CountingGenerator generator = new CountingGenerator();
    private final RecordingHooks hooks = new RecordingHooks();
    private final MemoryProvider storage = new MemoryProvider();
    private final LevelChunkSystem chunks = new LevelChunkSystem(this.level, new GenerationSteps(this.generator.proxy()),
            this.hooks, this.storage.proxy(), this.executor, 4, 8);

    @Test
    void aFullChunkPullsInTheRingsItsStepsNeed() {
        CompletableFuture<LevelChunk> full = this.chunks.getChunkFuture(0, 0);
        this.settle();

        LevelChunk chunk = full.join();
        assertSame(chunk, this.chunks.getLoadedChunk(0, 0));
        assertEquals(49, this.generator.generated.size(), "Chunks within 3 are generated");
        assertEquals(25, this.generator.populated.size(), "Chunks within 2 are populated");
        assertEquals(9, this.generator.finished.size(), "Chunks within 1 are finished");
        assertEquals(List.of(LevelChunk.key(0, 0)), this.hooks.lit);
        assertEquals(List.of(LevelChunk.key(0, 0)), this.hooks.full);
        assertEquals(1, this.chunks.getLoadedCount());
    }

    @Test
    void aNewChunkAnnouncesItsGenerationAndPopulation() {
        this.chunks.getChunkFuture(0, 0);
        this.settle();

        assertEquals(List.of(new FullChunk(LevelChunk.key(0, 0), true, true)), this.hooks.fullDetails);
    }

    @Test
    void aStoredFinishedChunkIsNotGeneratedAgain() {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                this.storage.stored.put(LevelChunk.key(dx, dz), ChunkGenerationStatus.FINISHED);
            }
        }

        CompletableFuture<LevelChunk> full = this.chunks.getChunkFuture(0, 0);
        this.settle();

        assertNotNull(full.join());
        assertTrue(this.generator.generated.isEmpty());
        assertTrue(this.generator.populated.isEmpty());
        assertTrue(this.generator.finished.isEmpty());
        assertEquals(List.of(new FullChunk(LevelChunk.key(0, 0), false, false)), this.hooks.fullDetails);
    }

    @Test
    void chunksStayLoadedUntilTheUnloadDelayEnds() {
        this.chunks.getChunkFuture(0, 0);
        this.settle();

        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS - 1);
        assertTrue(this.chunks.isChunkLoaded(0, 0));
        assertTrue(this.hooks.unloaded.isEmpty());

        this.tick(2);
        assertFalse(this.chunks.isChunkLoaded(0, 0));
        assertEquals(List.of(LevelChunk.key(0, 0)), this.hooks.unloaded);
        this.tick(1);
        assertTrue(this.hooks.discarded.contains(LevelChunk.key(0, 0)));
        assertEquals(49, this.hooks.discarded.size(), "Every unloaded chunk is discarded once saved");
    }

    @Test
    void aChunkWantedAgainRestartsItsUnloadDelay() {
        long key = LevelChunk.key(0, 0);
        this.chunks.getChunkFuture(0, 0);
        this.settle();
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS / 2);

        this.chunks.addTicket(key, ChunkTicketType.CHUNK_LOAD, "test", TaskPriority.NORMAL);
        this.settle();
        this.chunks.removeTicket(key, ChunkTicketType.CHUNK_LOAD, "test");
        this.settle();

        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS / 2 + 2);
        assertTrue(this.chunks.isChunkLoaded(key), "The delay counts from the second drop, not the first");

        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS / 2);
        assertFalse(this.chunks.isChunkLoaded(key));
    }

    @Test
    void unloadingEmptiesTheChunkBeforeItsSaveIsWritten() {
        long key = LevelChunk.key(0, 0);
        this.chunks.getChunkFuture(0, 0);
        this.settle();
        LevelChunk chunk = this.chunks.getLoadedChunk(key);

        this.storage.holdWrites = true;
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS + 1);

        assertFalse(this.chunks.isChunkLoaded(key));
        assertFalse(this.storage.stored.containsKey(key), "The save is still being written");
        assertEquals(ChunkGenerationStatus.NEW, chunk.getGenerationStatus(),
                "The chunk and its entities and block entities are gone before the write completes");
    }

    @Test
    void aReloadWaitsForTheUnloadSaveAndGetsANewChunk() {
        long key = LevelChunk.key(0, 0);
        this.chunks.getChunkFuture(0, 0);
        this.settle();
        LevelChunk unloaded = this.chunks.getLoadedChunk(key);

        this.storage.holdWrites = true;
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS + 1);
        CompletableFuture<LevelChunk> reload = this.chunks.getChunkFuture(0, 0);
        this.settle();
        assertFalse(reload.isDone(), "The reload waits for the unloaded chunk's save");

        this.storage.releaseWrites();
        this.settle();
        LevelChunk reloaded = reload.join();
        assertNotSame(unloaded, reloaded);
        assertEquals(ChunkGenerationStatus.FINISHED, reloaded.getGenerationStatus());
        assertEquals(49, this.generator.generated.size(), "The reload reads the saved chunks instead of generating them");
    }

    @Test
    void unloadingSavesEveryChunkAtTheStepItReached() {
        this.chunks.getChunkFuture(0, 0);
        this.settle();
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS + 2);

        assertEquals(49, this.storage.stored.size());
        assertEquals(ChunkGenerationStatus.FINISHED, this.storage.stored.get(LevelChunk.key(0, 0)));
        assertEquals(ChunkGenerationStatus.FINISHED, this.storage.stored.get(LevelChunk.key(1, 1)));
        assertEquals(ChunkGenerationStatus.POPULATED, this.storage.stored.get(LevelChunk.key(2, 0)));
        assertEquals(ChunkGenerationStatus.GENERATED, this.storage.stored.get(LevelChunk.key(3, -3)));
    }

    @Test
    void aCancelledUnloadSaveDoesNotStopTheChunkFromBeingSaved() {
        this.hooks.saveOnUnload = false;
        this.chunks.getChunkFuture(0, 0);
        this.settle();
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS + 2);

        assertFalse(this.storage.stored.containsKey(LevelChunk.key(0, 0)), "The full chunk's unload asked not to save");
        assertEquals(48, this.storage.stored.size(), "Chunks that never became full are saved all the same");
    }

    @Test
    void aTicketKeepsTheChunkLoaded() {
        long key = LevelChunk.key(0, 0);
        this.chunks.addTicket(key, ChunkTicketType.CHUNK_LOAD, "test", TaskPriority.NORMAL);
        this.settle();
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS * 2);
        assertTrue(this.chunks.isChunkLoaded(key));

        this.chunks.removeTicket(key, ChunkTicketType.CHUNK_LOAD, "test");
        this.tick(LevelChunkSystem.UNLOAD_DELAY_TICKS + 2);
        assertFalse(this.chunks.isChunkLoaded(key));
    }

    @Test
    void aFailedNeighbourFailsTheChunksWaitingOnIt() {
        this.generator.failing = key -> key == LevelChunk.key(2, 0);
        CompletableFuture<LevelChunk> full = this.chunks.getChunkFuture(0, 0);
        this.settle();

        CompletionException failure = assertThrows(CompletionException.class, full::join);
        NeighbourFailedException cascade = assertInstanceOf(NeighbourFailedException.class, failure.getCause());
        assertEquals("Generation failed on purpose", cascade.getCause().getMessage(),
                "The cascade points straight at the failure that started it");
        assertFalse(this.chunks.isChunkLoaded(0, 0));
        assertTrue(this.hooks.full.isEmpty());
    }

    @Test
    void aFailureDoesNotReachChunksThatDoNotNeedTheFailedOne() {
        this.generator.failing = key -> key == LevelChunk.key(20, 0);
        CompletableFuture<LevelChunk> failed = this.chunks.getChunkFuture(20, 0);
        CompletableFuture<LevelChunk> far = this.chunks.getChunkFuture(0, 0);
        this.settle();

        assertThrows(CompletionException.class, failed::join);
        assertNotNull(far.join());
    }

    @Test
    void closingSavesChunksStillOnTheirWayToFull() throws InterruptedException {
        this.chunks.getChunkFuture(0, 0);
        this.executor.runSome(49 + 12);
        List<Long> generatedBeforeClose = new ArrayList<>(this.generator.generated);

        AtomicBoolean closed = new AtomicBoolean();
        Thread workers = Thread.ofPlatform().name("Test chunk worker").start(() -> {
            while (!closed.get()) {
                this.executor.runSome(1);
                Thread.onSpinWait();
            }
        });
        try {
            this.chunks.close();
        } finally {
            closed.set(true);
            workers.join();
        }

        assertFalse(generatedBeforeClose.isEmpty());
        for (long key : this.generator.generated) {
            assertTrue(this.storage.stored.containsKey(key), "Generated chunk was not saved on close");
        }
        assertEquals(this.generator.generated.size(), this.storage.stored.size(), "Only generated chunks are saved");
        assertTrue(this.hooks.full.isEmpty());
    }

    @Test
    void closingRefusesNewWork() {
        this.chunks.close();
        CompletableFuture<LevelChunk> late = this.chunks.getChunkFuture(0, 0);
        this.settle();

        assertThrows(CompletionException.class, late::join);
    }

    /**
     * Runs workers and tick-thread callbacks until nothing is left to do.
     */
    private void settle() {
        do {
            this.executor.runAll();
            this.chunks.promoteReadyChunks();
        } while (!this.executor.isEmpty());
    }

    private void tick(int ticks) {
        for (int i = 0; i < ticks; i++) {
            this.chunks.tick();
            this.settle();
        }
    }

    private static class ManualExecutor implements Executor {
        private final Deque<Runnable> queued = new ArrayDeque<>();

        @Override
        public synchronized void execute(Runnable command) {
            this.queued.add(command);
        }

        private synchronized Runnable next() {
            return this.queued.poll();
        }

        private synchronized boolean isEmpty() {
            return this.queued.isEmpty();
        }

        private void runAll() {
            Runnable next;
            while ((next = this.next()) != null) {
                next.run();
            }
        }

        private void runSome(int count) {
            Runnable next;
            for (int i = 0; i < count && (next = this.next()) != null; i++) {
                next.run();
            }
        }
    }

    private static class CountingGenerator {
        private final List<Long> generated = new ArrayList<>();
        private final List<Long> populated = new ArrayList<>();
        private final List<Long> finished = new ArrayList<>();
        private LongPredicate failing = key -> false;

        private Generator proxy() {
            return InterfaceProxy.create(Generator.class, (Method method, Object[] arguments) -> {
                if (arguments == null || arguments.length < 4) {
                    return 0;
                }

                long key = LevelChunk.key((int) arguments[2], (int) arguments[3]);
                List<Long> calls = switch (method.getName()) {
                    case "generate" -> this.generated;
                    case "populate" -> this.populated;
                    default -> this.finished;
                };
                synchronized (this) {
                    if (method.getName().equals("generate") && this.failing.test(key)) {
                        throw new IllegalStateException("Generation failed on purpose");
                    }
                    calls.add(key);
                }
                return null;
            });
        }
    }

    private record FullChunk(long key, boolean newChunk, boolean populated) {
    }

    private static class RecordingHooks implements ChunkSystemHooks {
        private final List<Long> lit = new ArrayList<>();
        private final List<Long> full = new ArrayList<>();
        private final List<FullChunk> fullDetails = new ArrayList<>();
        private final List<Long> unloaded = new ArrayList<>();
        private final List<Long> discarded = new ArrayList<>();
        private boolean saveOnUnload = true;

        @Override
        public synchronized void lightChunk(LevelChunk chunk) {
            this.lit.add(chunk.getKey());
        }

        @Override
        public void chunkFull(LevelChunk chunk, boolean newChunk, boolean populated) {
            this.full.add(chunk.getKey());
            this.fullDetails.add(new FullChunk(chunk.getKey(), newChunk, populated));
        }

        @Override
        public boolean chunkUnloading(LevelChunk chunk) {
            return this.saveOnUnload;
        }

        @Override
        public void chunkUnloaded(LevelChunk chunk) {
            this.unloaded.add(chunk.getKey());
        }

        @Override
        public void chunkDiscarded(long key) {
            this.discarded.add(key);
        }
    }

    /**
     * Keeps only each chunk's generation status, which is all the chunk system reads back.
     */
    private static class MemoryProvider {
        private final Long2ObjectMap<ChunkGenerationStatus> stored = new Long2ObjectOpenHashMap<>();
        private final List<Runnable> heldWrites = new ArrayList<>();
        private boolean holdWrites;

        private LevelProvider proxy() {
            return InterfaceProxy.create(LevelProvider.class, (Method method, Object[] arguments) -> switch (method.getName()) {
                case "readChunk" -> this.read((int) arguments[0], (int) arguments[1]);
                case "decodeChunk" -> this.decode((Stored) arguments[0], (LevelChunkBuilder) arguments[1]);
                case "captureChunk" -> this.capture((LevelChunk) arguments[0]);
                case "writeChunk" -> this.write((Save) arguments[0]);
                default -> null;
            });
        }

        private synchronized CompletableFuture<Stored> read(int chunkX, int chunkZ) {
            ChunkGenerationStatus status = this.stored.get(LevelChunk.key(chunkX, chunkZ));
            return CompletableFuture.completedFuture(status == null ? null : new Stored(status));
        }

        private LevelChunk decode(Stored stored, LevelChunkBuilder builder) {
            builder.setSections(new LevelChunkSection[builder.getLevel().getSectionsCount()]);
            builder.setHeightMap(new int[256]);
            builder.setGenerationStatus(stored.status());
            return builder.build();
        }

        private Save capture(LevelChunk chunk) {
            return new Save(chunk.getKey(), chunk.getGenerationStatus());
        }

        private synchronized CompletableFuture<Void> write(Save save) {
            if (!this.holdWrites) {
                this.stored.put(save.key(), save.status());
                return CompletableFuture.completedFuture(null);
            }

            CompletableFuture<Void> written = new CompletableFuture<>();
            this.heldWrites.add(() -> {
                synchronized (this) {
                    this.stored.put(save.key(), save.status());
                }
                written.complete(null);
            });
            return written;
        }

        /**
         * Completes the writes held since {@link #holdWrites} was set, and writes right away from now on.
         */
        private void releaseWrites() {
            List<Runnable> writes;
            synchronized (this) {
                this.holdWrites = false;
                writes = new ArrayList<>(this.heldWrites);
                this.heldWrites.clear();
            }
            writes.forEach(Runnable::run);
        }
    }

    private record Stored(ChunkGenerationStatus status) implements LevelProvider.StoredChunk {
    }

    private record Save(long key, ChunkGenerationStatus status) implements LevelProvider.ChunkSave {
    }
}
