package org.cloudburstmc.server.testutil;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.level.biome.BiomeTypes;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.server.registry.GeneratorRegistry;

@UtilityClass
public class TestChunkGenerators {

    public static final Identifier TERRAIN = Identifier.from("test", "plugin_terrain");

    public static void register(GeneratorRegistry registry) {
        registry.registerCustom(TERRAIN, Settings.class, (seed, settings) -> (chunk, random) -> {
            chunk.fillBiome(BiomeTypes.COLD_TAIGA);
            chunk.setBlockState(0, settings.surfaceY(), 0, seed == 42 ? BlockStates.GOLD_BLOCK : BlockStates.STONE);
        });
    }

    public record Settings(int surfaceY) {
    }
}
