package org.cloudburstmc.server.level.chunk.system;

import org.cloudburstmc.server.level.chunk.LevelChunk;

/**
 * What a {@link LevelChunkSystem} asks of its level as chunks move through their steps.
 *
 * <p>The chunk system owns the order chunks load, generate, light, promote and unload in. Everything a level does in
 * response, such as ticking, events and light outside the chunk, happens through these calls.
 */
public interface ChunkSystemHooks {

    /**
     * Lights a finished chunk. Runs on a worker holding the lit step's area claim.
     */
    void lightChunk(LevelChunk chunk);

    /**
     * Makes a chunk that just became full part of the level. Runs on the tick thread after the chunk is marked full.
     *
     * @param newChunk  whether the chunk was generated in this load rather than read finished from storage
     * @param populated whether the chunk was populated in this load
     */
    void chunkFull(LevelChunk chunk, boolean newChunk, boolean populated);

    /**
     * Announces that a full chunk is about to unload. Runs on the tick thread while the chunk is still full.
     *
     * @return whether the chunk should be saved
     */
    boolean chunkUnloading(LevelChunk chunk);

    /**
     * Takes a full chunk out of the level once the chunk system dropped it. Runs on the tick thread before the chunk
     * is saved.
     */
    void chunkUnloaded(LevelChunk chunk);

    /**
     * Forgets what the level still keeps for an unloaded chunk, once its save finished and nothing loaded it again.
     * Runs on the tick thread.
     */
    void chunkDiscarded(long key);
}
