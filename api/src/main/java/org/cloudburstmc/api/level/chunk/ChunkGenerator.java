package org.cloudburstmc.api.level.chunk;

import java.util.random.RandomGenerator;

/**
 * Generates new chunks. Implementations must support concurrent calls for different chunks.
 */
@FunctionalInterface
public interface ChunkGenerator {

    /**
     * Generates terrain and biomes for one chunk. Do not load other chunks from this callback.
     *
     * @param chunk  the writable chunk being generated
     * @param random the deterministic random source for this chunk
     */
    void generate(ChunkGenerationData chunk, RandomGenerator random);

    /**
     * @return the level's sea level, which defaults to 63
     */
    default int getSeaLevel() {
        return 63;
    }
}
