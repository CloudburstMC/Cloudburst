package org.cloudburstmc.server.level;

import org.cloudburstmc.api.event.level.ChunkLoadEvent;
import org.cloudburstmc.api.event.level.ChunkPopulateEvent;
import org.cloudburstmc.api.event.level.ChunkUnloadEvent;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.system.ChunkSystemHooks;

/**
 * Connects a level's chunk system to the level: block and liquid ticks, light outside a chunk, the end dimension and
 * chunk events.
 */
public class LevelChunkHooks implements ChunkSystemHooks {

    private final CloudLevel level;

    public LevelChunkHooks(CloudLevel level) {
        this.level = level;
    }

    @Override
    public void lightChunk(LevelChunk chunk) {
        this.level.lightChunk(chunk);
    }

    @Override
    public void chunkFull(LevelChunk chunk, boolean newChunk, boolean populated) {
        this.level.registerTickContainers(chunk.getKey());
        chunk.initialize();
        chunk.replayRestoredTicks();
        if (newChunk) {
            EndDimension.onChunkGenerated(this.level, chunk);
        }

        this.level.getServer().getEventManager().fire(new ChunkLoadEvent(chunk, newChunk));
        if (populated) {
            this.level.getServer().getEventManager().fire(new ChunkPopulateEvent(chunk));
        }
    }

    @Override
    public boolean chunkUnloading(LevelChunk chunk) {
        ChunkUnloadEvent event = new ChunkUnloadEvent(chunk, true);
        this.level.getServer().getEventManager().fire(event);
        return event.isSaveChunk();
    }

    @Override
    public void chunkUnloaded(LevelChunk chunk) {
        this.level.unregisterTickContainers(chunk.getKey());
    }

    @Override
    public void chunkDiscarded(long key) {
        this.level.removeTickContainers(key);
    }
}
