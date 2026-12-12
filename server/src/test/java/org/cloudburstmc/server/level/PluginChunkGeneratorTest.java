package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.level.biome.BiomeTypes;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.cloudburstmc.server.level.provider.leveldb.serializer.LevelDBDataSerializer;
import org.cloudburstmc.server.registry.CloudBiomeRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestChunkGenerators;
import org.cloudburstmc.server.testutil.TestChunkGenerators.Settings;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.*;

class PluginChunkGeneratorTest {

    @Test
    void reopensSavedTerrainAndUsesTheSavedSeedAndSettingsForNewChunks() {
        CloudServer server = HeadlessServer.get();
        String id = "test-plugin-generated-world";
        Settings settings = new Settings(63);
        CloudLevel level = server.levelBuilder(id)
                .seed(42)
                .generator(TestChunkGenerators.TERRAIN)
                .generatorSettings(settings)
                .load().join();
        try {
            CloudChunk generated = level.getChunk(0, 0);
            assertTerrain(generated, settings);
            generated.setBlockState(1, settings.surfaceY(), 0, BlockStates.DIAMOND_BLOCK);
        } finally {
            assertTrue(server.unloadLevel(level));
        }

        CloudLevel reopened = server.levelBuilder(id).seed(123).load().join();
        try {
            assertEquals(42L, reopened.getSeed());
            assertEquals(TestChunkGenerators.TERRAIN, reopened.getGeneratorId());
            assertEquals(settings, reopened.getGeneratorSettings(Settings.class).orElseThrow());
            CloudChunk saved = reopened.getChunk(0, 0);
            assertTerrain(saved, settings);
            assertEquals(BlockStates.DIAMOND_BLOCK, saved.getBlockState(1, settings.surfaceY(), 0));
            assertTerrain(reopened.getChunk(10, -10), settings);
        } finally {
            assertTrue(server.unloadLevel(reopened));
        }
    }

    @Test
    void rejectsUnknownGeneratorSettings() {
        CloudServer server = HeadlessServer.get();
        CompletionException failure = assertThrows(CompletionException.class, () -> server
                .levelBuilder("test-invalid-plugin-generator-settings")
                .generator(TestChunkGenerators.TERRAIN)
                .generatorOptions("""
                        {"surfaceY":63,"unexpected":true}
                        """)
                .load().join());

        IllegalArgumentException cause = assertInstanceOf(IllegalArgumentException.class, failure.getCause());
        assertEquals("Invalid settings for generator " + TestChunkGenerators.TERRAIN, cause.getMessage());
    }

    @Test
    void refusesToOpenSavedWorldWhenItsGeneratorIsMissing() throws IOException {
        CloudServer server = HeadlessServer.get();
        String id = "test-missing-plugin-generator";
        CloudLevel level = server.levelBuilder(id)
                .generator(TestChunkGenerators.TERRAIN)
                .generatorSettings(new Settings(63))
                .load().join();
        assertTrue(server.unloadLevel(level));

        Path directory = server.getLevelManager().getLevelsPath().resolve(id);
        CloudLevelData data = LevelDBDataSerializer.INSTANCE.load(new CloudLevelData(), directory).orElseThrow();
        Identifier missing = Identifier.from("test", "missing_generator");
        data.setGenerator(missing);
        LevelDBDataSerializer.INSTANCE.save(data, directory);

        CompletionException failure = assertThrows(CompletionException.class, () -> server.levelBuilder(id).load().join());
        assertTrue(failure.getCause().getMessage().contains(missing.toString()));
        assertNull(server.getLevel(id));
    }

    private static void assertTerrain(CloudChunk chunk, Settings settings) {
        int y = settings.surfaceY();
        int biome = CloudBiomeRegistry.get().getRuntimeId(BiomeTypes.COLD_TAIGA);
        assertEquals(BlockStates.GOLD_BLOCK, chunk.getBlockState(0, y, 0));
        assertEquals(biome, chunk.getBiome(0, y, 0));
        assertEquals(biome, chunk.getBiome(15, chunk.getLevel().getMaxHeight() - 1, 15));
    }
}
