package org.cloudburstmc.api.level.chunk;

/**
 * Creates a chunk generator for a level from its saved settings.
 *
 * @param <T> the settings type
 */
@FunctionalInterface
public interface ChunkGeneratorFactory<T> {

    /**
     * @param seed     the level seed
     * @param settings the decoded generator settings
     * @return the generator for the level
     */
    ChunkGenerator create(long seed, T settings);
}
