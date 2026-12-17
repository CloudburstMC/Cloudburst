package org.cloudburstmc.server.level.light;

import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.DimensionHeight;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.TestLevels;
import org.junit.jupiter.api.Test;

import java.util.function.LongFunction;

import static org.junit.jupiter.api.Assertions.*;

class ChunkLightAccessTest {

    private static final int MIN_HEIGHT = DimensionHeight.OVERWORLD.getMinHeight();
    private static final int MAX_HEIGHT = DimensionHeight.OVERWORLD.getMaxHeight();

    @Test
    void lightWritesReachTheChunkWithoutDirtyingIt() {
        LevelChunk chunk = new LevelChunk(0, 0, TestLevels.level(MIN_HEIGHT, MAX_HEIGHT));
        ChunkLightAccess access = new ChunkLightAccess(LightChannel.BLOCK, MIN_HEIGHT, MAX_HEIGHT,
                new LightStateCache(BlockTestRegistry.get()), LightArea.around(0, 0, 0, key -> chunk));

        assertTrue(access.isLoaded(0, 0));
        access.setLight(0, 64, 0, 9);

        assertEquals(9, chunk.getBlockLight(0, 64, 0));
        assertEquals(9, chunk.getLight().section(LightChannel.BLOCK, (64 - MIN_HEIGHT) >> 4)
                .get(LevelChunkSection.blockIndex(0, (64 - MIN_HEIGHT) & 15, 0)));
        assertFalse(chunk.isDirty());
    }

    @Test
    void skyLightNeverCreatesBlockSectionsOrDirtiesTheChunk() {
        Level level = TestLevels.level(MIN_HEIGHT, MAX_HEIGHT);
        LevelChunk chunk = new LevelChunk(0, 0, level);
        chunk.setBlockState(0, MIN_HEIGHT, 0, BlockLayer.PRIMARY,
                BlockTypes.BEDROCK.getDefaultState());

        chunk.advanceGenerationStatus(ChunkGenerationStatus.GENERATED);
        chunk.acknowledgeSave(chunk.captureSaveRevision());
        assertFalse(chunk.isDirty());

        LightStateCache states = new LightStateCache(BlockTestRegistry.get());
        ChunkLightAccess access = new ChunkLightAccess(LightChannel.SKY,
                MIN_HEIGHT, MAX_HEIGHT,
                states, LightArea.around(0, 0, 0, key -> chunk));
        LightPropagation propagation = new LightPropagation(LightChannel.SKY);
        SkyLightEngine.initialize(access, 0, 0);
        SkyLightEngine.spread(access, 0, 0, propagation);
        LightTestGrid.drain(access, propagation);

        assertEquals(15, chunk.getSkyLight(0, 300, 0));

        assertNull(chunk.getSection((300 - MIN_HEIGHT) >> 4));

        assertFalse(chunk.isDirty());
    }

    @Test
    void bothLightChannelsUseAbsoluteCoordinatesAndResolveTheAreaOnce() {
        BlockState water = BlockTestRegistry.get().getBlock(BlockTypes.WATER);

        for (LightChannel channel : LightChannel.values()) {
            Level level = TestLevels.level(MIN_HEIGHT, MAX_HEIGHT);
            LevelChunk chunk = new LevelChunk(-2, 1, level);
            chunk.setBlockState(15, 64, 1, BlockLayer.PRIMARY, BlockStates.AIR);
            chunk.setBlockState(15, 64, 1, BlockLayer.SECONDARY, water);
            int index = LevelChunkSection.blockIndex(15, (64 - MIN_HEIGHT) & 15, 1);
            chunk.getLight().section(LightChannel.BLOCK, (64 - MIN_HEIGHT) >> 4).set(index, 7);
            chunk.getLight().section(LightChannel.SKY, (64 - MIN_HEIGHT) >> 4).set(index, 12);
            int[] lookups = {0};
            LongFunction<LevelChunk> views = key -> {
                lookups[0]++;
                return key == LevelChunk.key(-2, 1) ? chunk : null;
            };
            ChunkLightAccess access = new ChunkLightAccess(channel,
                    MIN_HEIGHT, MAX_HEIGHT,
                    new LightStateCache(BlockTestRegistry.get()), LightArea.around(-2, 1, 1, views));
            assertEquals(9, lookups[0]);

            Vector3i position = Vector3i.from(-17, 64, 17);
            assertEquals(BlockStates.AIR, access.primary(position.getX(), position.getY(), position.getZ()));
            assertEquals(water, access.secondary(position.getX(), position.getY(), position.getZ()));
            assertEquals(channel == LightChannel.BLOCK ? 7 : 12,
                    access.light(position.getX(), position.getY(), position.getZ()));
            access.setLight(position.getX(), position.getY(), position.getZ(), 9);
            assertEquals(9, channel == LightChannel.BLOCK
                    ? chunk.getBlockLight(15, 64, 1) : chunk.getSkyLight(15, 64, 1));

            Vector3i unloaded = Vector3i.from(0, 64, 0);
            assertFalse(access.isLoaded(unloaded.getX(), unloaded.getZ()));
            assertEquals(BlockStates.AIR, access.primary(unloaded.getX(), unloaded.getY(), unloaded.getZ()));
            assertEquals(BlockStates.AIR, access.secondary(unloaded.getX(), unloaded.getY(), unloaded.getZ()));
            assertEquals(0, access.light(unloaded.getX(), unloaded.getY(), unloaded.getZ()));
            access.setLight(unloaded.getX(), unloaded.getY(), unloaded.getZ(), 10);
            assertEquals(0, access.light(unloaded.getX(), unloaded.getY(), unloaded.getZ()));

            assertEquals(0, access.light(position.getX(), 320, position.getZ()));
            access.setLight(position.getX(), -65, position.getZ(), 10);
            assertEquals(9, lookups[0]);

            ChunkLightAccess fresh = new ChunkLightAccess(channel,
                    MIN_HEIGHT, MAX_HEIGHT,
                    new LightStateCache(BlockTestRegistry.get()), LightArea.around(-2, 1, 0, views));
            assertEquals(9, fresh.light(position.getX(), position.getY(), position.getZ()));
            assertEquals(10, lookups[0]);
        }
    }
}
