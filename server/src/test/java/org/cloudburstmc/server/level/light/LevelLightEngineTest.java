package org.cloudburstmc.server.level.light;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.TestLevels;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class LevelLightEngineTest {

    private final Level level = TestLevels.level(0, 16);
    private final Map<Long, LevelChunk> chunks = new ConcurrentHashMap<>();
    private final List<LevelChunk> ownedChunks = new ArrayList<>();
    private final LightTestTasks tasks = new LightTestTasks();
    private final LevelLightEngine engine = this.engine(this.tasks);

    @AfterEach
    void unloadChunks() {
        this.engine.close();
        for (LevelChunk chunk : this.ownedChunks) {
            chunk.unload();
        }
    }

    @Test
    void lightingAChunkLightsItsOpenSky() {
        LevelChunk chunk = this.createChunk(0);

        this.engine.lightChunk(0, 0);

        assertEquals(15, chunk.getSkyLight(8, 15, 8));
        assertTrue(this.engine.isIdle());
    }

    @Test
    void lightingAChunkSpreadsItsLightIntoNeighbours() {
        LevelChunk source = this.createChunk(0);
        LevelChunk neighbour = this.createChunk(1);
        source.setBlockState(15, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());

        this.engine.lightChunk(0, 0);

        assertEquals(14, neighbour.getBlockLight(0, 8, 8));
    }

    @Test
    void lightingAChunkKeepsTheLightOfLitNeighbours() {
        LevelChunk center = this.createChunk(0);
        LevelChunk neighbour = this.createChunk(1);
        neighbour.setBlockState(0, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());

        this.engine.lightChunk(1, 0);
        this.engine.lightChunk(0, 0);

        assertEquals(14, center.getBlockLight(15, 8, 8));
    }

    @Test
    void storedLightLosesLightFromANeighbourSourceRemovedSinceTheSave() {
        LevelChunk source = this.createChunk(0);
        LevelChunk stored = this.createChunk(1);
        source.setBlockState(15, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        this.engine.lightChunk(0, 0);
        this.engine.lightChunk(1, 0);
        assertEquals(14, stored.getBlockLight(0, 8, 8));

        LevelChunk reloaded = this.reloadWithStoredLight(stored);
        LevelChunk emptied = this.reloadDark(source);
        emptied.setBlockState(15, 8, 8, BlockLayer.PRIMARY, BlockStates.AIR);
        this.engine.lightChunk(0, 0);
        this.engine.lightChunk(1, 0);

        assertEquals(0, reloaded.getBlockLight(0, 8, 8));
        assertEquals(0, reloaded.getBlockLight(5, 8, 8));
        this.assertSameAsLitFromScratch(emptied, reloaded);
    }

    @Test
    void storedLightGainsLightFromANeighbourSourceAddedSinceTheSave() {
        LevelChunk source = this.createChunk(0);
        LevelChunk stored = this.createChunk(1);
        this.engine.lightChunk(0, 0);
        this.engine.lightChunk(1, 0);

        LevelChunk reloaded = this.reloadWithStoredLight(stored);
        LevelChunk lit = this.reloadDark(source);
        lit.setBlockState(15, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        this.engine.lightChunk(1, 0);
        this.engine.lightChunk(0, 0);

        assertEquals(14, reloaded.getBlockLight(0, 8, 8));
        assertEquals(9, reloaded.getBlockLight(5, 8, 8));
        this.assertSameAsLitFromScratch(lit, reloaded);
    }

    @Test
    void storedLightKeepsItsOwnLightWithoutRelightingIt() {
        LevelChunk stored = this.createChunk(0);
        stored.setBlockState(8, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        this.engine.lightChunk(0, 0);

        LevelChunk reloaded = this.reloadWithStoredLight(stored);
        assertEquals(ChunkLight.Status.STORED, reloaded.getLight().getStatus());
        this.engine.lightChunk(0, 0);

        assertEquals(ChunkLight.Status.LIT, reloaded.getLight().getStatus());
        assertEquals(15, reloaded.getBlockLight(8, 8, 8));
        assertEquals(12, reloaded.getBlockLight(11, 8, 8));
    }

    @Test
    void writingABlockIntoStoredLightLightsTheChunkFromScratch() {
        LevelChunk stored = this.createChunk(0);
        this.engine.lightChunk(0, 0);

        LevelChunk reloaded = this.reloadWithStoredLight(stored);
        reloaded.setBlockState(8, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        assertEquals(ChunkLight.Status.DARK, reloaded.getLight().getStatus());
        this.engine.lightChunk(0, 0);

        assertEquals(15, reloaded.getBlockLight(8, 8, 8));
        assertEquals(14, reloaded.getBlockLight(9, 8, 8));
    }

    @Test
    void blockChangesRelightAroundThem() {
        LevelChunk chunk = this.createChunk(0);
        this.engine.lightChunk(0, 0);

        chunk.setBlockState(0, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        CompletableFuture<Void> placed = this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));
        this.tasks.drain(this.engine);

        placed.join();
        assertEquals(15, chunk.getBlockLight(0, 8, 8));
        assertEquals(14, chunk.getBlockLight(1, 8, 8));

        chunk.setBlockState(0, 8, 8, BlockLayer.PRIMARY, BlockStates.AIR);
        this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));
        this.tasks.drain(this.engine);

        assertEquals(0, chunk.getBlockLight(1, 8, 8));
    }

    @Test
    void waitingChangesInOneChunkShareOneTask() {
        LevelChunk chunk = this.createChunk(0);
        this.engine.lightChunk(0, 0);
        chunk.setBlockState(0, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        chunk.setBlockState(5, 8, 5, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());

        List<CompletableFuture<Void>> updates = new ArrayList<>();
        updates.add(this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8))));
        for (int request = 0; request < 128; request++) {
            updates.add(this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(5, 8, 5))));
        }

        assertEquals(1, this.tasks.pendingCount());
        this.tasks.drain(this.engine);

        updates.forEach(CompletableFuture::join);
        assertEquals(15, chunk.getBlockLight(0, 8, 8));
        assertEquals(15, chunk.getBlockLight(5, 8, 5));
    }

    @Test
    void changesAfterATaskStartsUseAnotherTask() {
        LevelChunk chunk = this.createChunk(0);
        this.engine.lightChunk(0, 0);

        chunk.setBlockState(0, 8, 8, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        CompletableFuture<Void> first = this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));
        this.tasks.runNext();

        chunk.setBlockState(0, 8, 8, BlockLayer.PRIMARY, BlockStates.AIR);
        CompletableFuture<Void> second = this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));
        assertEquals(1, this.tasks.pendingCount());
        this.tasks.drain(this.engine);

        first.join();
        second.join();
        assertEquals(0, chunk.getBlockLight(0, 8, 8));
        assertEquals(0, chunk.getBlockLight(1, 8, 8));
    }

    @Test
    void changesInSeparateChunksGetSeparateTasks() {
        this.createChunk(0);
        this.createChunk(10);

        this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8), LightPositions.pack(160, 8, 8)));

        assertEquals(2, this.tasks.pendingCount());
        this.tasks.drain(this.engine);
    }

    @Test
    void updatesClaimTheChunksTheyReadAndWrite() {
        this.createChunk(0);
        List<Integer> radii = new ArrayList<>();
        LevelLightEngine engine = this.engine((chunkX, chunkZ, radius, work) -> {
            radii.add(radius);
            work.run();
            return CompletableFuture.completedFuture(null);
        });

        engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));

        assertEquals(List.of(LevelLightEngine.UPDATE_RADIUS), radii);
    }

    @Test
    void refusedTasksStopLighting() {
        this.createChunk(0);
        LevelLightEngine engine = this.engine((chunkX, chunkZ, radius, work) ->
                CompletableFuture.failedFuture(new RejectedExecutionException("Workers stopped")));

        CompletableFuture<Void> update = engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));

        assertThrows(CompletionException.class, update::join);
        assertThrows(CompletionException.class, engine::checkFailure);
        assertTrue(engine.isIdle());
        assertTrue(engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8))).isCompletedExceptionally());
    }

    @Test
    void aFailedTaskFailsItsUpdateAndStopsLighting() {
        LightTestTasks tasks = new LightTestTasks();
        LevelLightEngine engine = new LevelLightEngine(BlockTestRegistry.get(), 0, 16, true, key -> {
            throw new IllegalStateException("Broken chunk lookup");
        }, tasks);

        CompletableFuture<Void> update = engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));
        tasks.runNext();

        assertThrows(CompletionException.class, update::join);
        assertThrows(CompletionException.class, engine::checkFailure);
    }

    @Test
    void closingFailsWaitingUpdates() {
        this.createChunk(0);
        CompletableFuture<Void> update = this.engine.blocksChanged(LongArrayList.of(LightPositions.pack(0, 8, 8)));

        this.engine.close();
        this.tasks.runNext();

        CompletionException failure = assertThrows(CompletionException.class, update::join);
        assertInstanceOf(CancellationException.class, failure.getCause());
        assertTrue(this.engine.isIdle());
        this.engine.checkFailure();
    }

    private LevelLightEngine engine(LevelLightEngine.AreaExecutor executor) {
        return new LevelLightEngine(BlockTestRegistry.get(), 0, 16, true, this.chunks::get, executor);
    }

    /**
     * Replaces a lit chunk with a copy of its blocks holding its light as read back from storage.
     */
    private LevelChunk reloadWithStoredLight(LevelChunk saved) {
        ByteBuf stored = StoredLight.write(saved.getLight(), BlockTestRegistry.get(), 0, 0);
        assertNotNull(stored);
        try {
            ChunkLight light = StoredLight.read(stored, BlockTestRegistry.get(), 0, 0, saved.getLight().sectionCount());
            assertNotNull(light);
            return this.replace(saved, light);
        } finally {
            stored.release();
        }
    }

    /**
     * Replaces a chunk with a copy of its blocks and no light.
     */
    private LevelChunk reloadDark(LevelChunk saved) {
        return this.replace(saved, null);
    }

    private LevelChunk replace(LevelChunk saved, @Nullable ChunkLight light) {
        LevelChunkSection[] sections = saved.getSections().clone();
        for (int i = 0; i < sections.length; i++) {
            sections[i] = sections[i] == null ? null : sections[i].copy();
        }

        LevelChunk chunk = new LevelChunk(saved.getX(), saved.getZ(), this.level, sections, saved.getHeightMap(),
                ChunkGenerationStatus.FINISHED, light, List.of());
        this.ownedChunks.add(chunk);
        this.chunks.put(chunk.getKey(), chunk);
        return chunk;
    }

    /**
     * Asserts that the chunks hold the light they would hold if every one were lit from scratch.
     */
    private void assertSameAsLitFromScratch(LevelChunk... actual) {
        Map<Long, LevelChunk> fresh = new HashMap<>();
        LevelLightEngine freshEngine = new LevelLightEngine(BlockTestRegistry.get(), 0, 16, true, fresh::get, this.tasks);
        for (LevelChunk chunk : actual) {
            LevelChunkSection[] sections = chunk.getSections().clone();
            for (int i = 0; i < sections.length; i++) {
                sections[i] = sections[i] == null ? null : sections[i].copy();
            }
            LevelChunk copy = new LevelChunk(chunk.getX(), chunk.getZ(), this.level, sections, chunk.getHeightMap(),
                    ChunkGenerationStatus.FINISHED, null, List.of());
            this.ownedChunks.add(copy);
            fresh.put(copy.getKey(), copy);
        }
        for (LevelChunk chunk : actual) {
            freshEngine.lightChunk(chunk.getX(), chunk.getZ());
        }

        for (LevelChunk chunk : actual) {
            LevelChunk expected = fresh.get(chunk.getKey());
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < 16; y++) {
                        assertEquals(expected.getBlockLight(x, y, z), chunk.getBlockLight(x, y, z),
                                "block light at " + x + "," + y + "," + z + " of chunk " + chunk.getX());
                        assertEquals(expected.getSkyLight(x, y, z), chunk.getSkyLight(x, y, z),
                                "sky light at " + x + "," + y + "," + z + " of chunk " + chunk.getX());
                    }
                }
            }
        }
    }

    private LevelChunk createChunk(int x) {
        LevelChunk chunk = new LevelChunk(x, 0, this.level);
        this.ownedChunks.add(chunk);
        this.chunks.put(chunk.getKey(), chunk);
        return chunk;
    }
}
