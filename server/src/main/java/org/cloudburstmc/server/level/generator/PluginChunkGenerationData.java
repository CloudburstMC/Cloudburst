package org.cloudburstmc.server.level.generator;

import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.level.biome.BiomeType;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.level.chunk.ChunkGenerationData;
import org.cloudburstmc.server.registry.CloudBiomeRegistry;

@RequiredArgsConstructor
public class PluginChunkGenerationData implements ChunkGenerationData {

    private final Chunk chunk;

    @Override
    public int getX() {
        return this.chunk.getX();
    }

    @Override
    public int getZ() {
        return this.chunk.getZ();
    }

    @Override
    public int getMinHeight() {
        return this.chunk.getLevel().getMinHeight();
    }

    @Override
    public int getMaxHeight() {
        return this.chunk.getLevel().getMaxHeight();
    }

    @Override
    public BlockState getBlockState(int x, int y, int z) {
        return this.chunk.getBlockState(x, y, z);
    }

    @Override
    public void setBlockState(int x, int y, int z, BlockState state) {
        this.chunk.setBlockState(x, y, z, state);
    }

    @Override
    public void setBiome(int x, int y, int z, BiomeType biome) {
        this.chunk.setBiome(x, y, z, runtimeId(biome));
    }

    @Override
    public void fillColumnBiome(int x, int z, BiomeType biome) {
        this.chunk.fillColumnBiome(x, z, runtimeId(biome));
    }

    @Override
    public void fillBiome(BiomeType biome) {
        this.chunk.fillBiome(runtimeId(biome));
    }

    private static int runtimeId(BiomeType biome) {
        int id = CloudBiomeRegistry.get().getRuntimeId(biome);
        if (id < 0) {
            throw new IllegalArgumentException("Unknown biome: " + biome.getId());
        }
        return id;
    }
}
