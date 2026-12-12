package org.cloudburstmc.server.level.generator;

import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.level.chunk.ChunkGenerator;

import java.util.random.RandomGenerator;

public record PluginChunkGenerator(ChunkGenerator delegate, Object settings) implements Generator {

    @Override
    public int getSeaLevel() {
        return this.delegate.getSeaLevel();
    }

    @Override
    public void generate(RandomGenerator random, Chunk chunk, int chunkX, int chunkZ) {
        this.delegate.generate(new PluginChunkGenerationData(chunk), random);
    }

    @Override
    public void populate(RandomGenerator random, GenerationRegion region, int chunkX, int chunkZ) {
    }

    @Override
    public void finish(RandomGenerator random, GenerationRegion region, int chunkX, int chunkZ) {
    }
}
