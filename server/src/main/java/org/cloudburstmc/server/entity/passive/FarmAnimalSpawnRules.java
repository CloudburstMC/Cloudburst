package org.cloudburstmc.server.entity.passive;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.level.biome.BiomeType;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.registry.CloudBiomeRegistry;

import java.util.Set;

import static org.cloudburstmc.api.level.biome.BiomeTypes.*;

@UtilityClass
public class FarmAnimalSpawnRules {

    private static final Set<BiomeType> COLD_BIOMES = Set.of(
            COLD_BEACH, COLD_OCEAN, COLD_TAIGA, COLD_TAIGA_HILLS, COLD_TAIGA_MUTATED,
            DEEP_COLD_OCEAN, DEEP_DARK, DEEP_FROZEN_OCEAN, EXTREME_HILLS, EXTREME_HILLS_EDGE,
            EXTREME_HILLS_MUTATED, EXTREME_HILLS_PLUS_TREES, EXTREME_HILLS_PLUS_TREES_MUTATED,
            FROZEN_OCEAN, FROZEN_PEAKS, FROZEN_RIVER, GROVE, ICE_MOUNTAINS, ICE_PLAINS, ICE_PLAINS_SPIKES,
            JAGGED_PEAKS, LEGACY_FROZEN_OCEAN, MEGA_TAIGA, MEGA_TAIGA_HILLS, REDWOOD_TAIGA_HILLS_MUTATED,
            REDWOOD_TAIGA_MUTATED, SNOWY_SLOPES, STONY_PEAKS, TAIGA, TAIGA_HILLS, TAIGA_MUTATED, THE_END
    );

    private static final Set<BiomeType> WARM_BIOMES = Set.of(
            BAMBOO_JUNGLE, BAMBOO_JUNGLE_HILLS, BASALT_DELTAS, CRIMSON_FOREST, DEEP_LUKEWARM_OCEAN,
            DEEP_WARM_OCEAN, DESERT, DESERT_HILLS, DESERT_MUTATED, HELL, JUNGLE, JUNGLE_EDGE,
            JUNGLE_EDGE_MUTATED, JUNGLE_HILLS, JUNGLE_MUTATED, LUKEWARM_OCEAN, MANGROVE_SWAMP, MESA,
            MESA_BRYCE, MESA_PLATEAU, MESA_PLATEAU_MUTATED, MESA_PLATEAU_STONE,
            MESA_PLATEAU_STONE_MUTATED, SAVANNA, SAVANNA_MUTATED, SAVANNA_PLATEAU,
            SAVANNA_PLATEAU_MUTATED, SOULSAND_VALLEY, WARM_OCEAN, WARPED_FOREST
    );

    public static FarmAnimalClimate climateAt(CloudLevel level, @Nullable LevelChunk chunk, Vector3f position) {
        if (chunk == null) {
            return FarmAnimalClimate.TEMPERATE;
        }

        int y = Math.clamp(position.getFloorY(), level.getMinHeight(), level.getMaxHeight() - 1);
        int biomeId = chunk.getBiome(position.getFloorX() & 15, y, position.getFloorZ() & 15);
        return climateFor(CloudBiomeRegistry.get().getType(biomeId));
    }

    public static FarmAnimalClimate climateFor(@Nullable BiomeType biome) {
        if (biome != null) {
            if (WARM_BIOMES.contains(biome)) {
                return FarmAnimalClimate.WARM;
            }

            if (COLD_BIOMES.contains(biome)) {
                return FarmAnimalClimate.COLD;
            }
        }

        return FarmAnimalClimate.TEMPERATE;
    }

    public static DyeColor sheepColor(FarmAnimalClimate climate, int roll) {
        if (roll < 164) {
            return DyeColor.PINK;
        }

        return switch (climate) {
            case COLD -> fleeceColor(roll, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.WHITE, DyeColor.BROWN, DyeColor.BLACK);
            case WARM -> fleeceColor(roll, DyeColor.GRAY, DyeColor.LIGHT_GRAY, DyeColor.WHITE, DyeColor.BLACK, DyeColor.BROWN);
            case TEMPERATE -> fleeceColor(roll, DyeColor.BLACK, DyeColor.GRAY, DyeColor.LIGHT_GRAY, DyeColor.BROWN, DyeColor.WHITE);
        };
    }

    private static DyeColor fleeceColor(int roll, DyeColor first, DyeColor second, DyeColor third, DyeColor fourth, DyeColor common) {
        return switch ((roll - 164) / 5_000) {
            case 0 -> first;
            case 1 -> second;
            case 2 -> third;
            default -> roll < 18_164 ? fourth : common;
        };
    }
}
