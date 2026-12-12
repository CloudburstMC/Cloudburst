package org.cloudburstmc.api.level.chunk;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.level.LevelHeightAccessor;
import org.cloudburstmc.api.level.biome.BiomeType;

/**
 * Writable data for the current chunk. Valid only during {@link ChunkGenerator#generate}.
 * Block and biome coordinates use local X and Z (0 to 15) and world Y.
 */
public interface ChunkGenerationData extends LevelHeightAccessor {

    /**
     * @return the chunk X coordinate
     */
    int getX();

    /**
     * @return the chunk Z coordinate
     */
    int getZ();

    /**
     * @param x local X
     * @param y world Y
     * @param z local Z
     * @return the block state on the primary layer
     */
    BlockState getBlockState(int x, int y, int z);

    /**
     * Sets a block on the primary layer.
     *
     * @param x     local X
     * @param y     world Y
     * @param z     local Z
     * @param state block state
     */
    void setBlockState(int x, int y, int z, BlockState state);

    /**
     * @param x     local X
     * @param y     world Y
     * @param z     local Z
     * @param biome registered biome type
     */
    void setBiome(int x, int y, int z, BiomeType biome);

    /**
     * Sets a biome throughout a column.
     *
     * @param x     local X
     * @param z     local Z
     * @param biome registered biome type
     */
    void fillColumnBiome(int x, int z, BiomeType biome);

    /**
     * Sets a single biome throughout the chunk.
     *
     * @param biome registered biome type
     */
    void fillBiome(BiomeType biome);
}
