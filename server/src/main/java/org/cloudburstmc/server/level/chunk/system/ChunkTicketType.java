package org.cloudburstmc.server.level.chunk.system;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Why a chunk is kept loaded and ticked. Each ticket asks for the chunk to be full.
 */
@Getter
@RequiredArgsConstructor
public enum ChunkTicketType {
    /**
     * Held until a requested chunk load completes.
     */
    CHUNK_LOAD(TaskPriority.NORMAL),
    /**
     * Held by a player for every chunk in view.
     */
    PLAYER_VIEW(TaskPriority.NORMAL),
    /**
     * Held for a while around a place a player is about to arrive at.
     */
    PRELOAD(TaskPriority.HIGH),
    /**
     * Held by a plugin until the plugin removes it.
     */
    PLUGIN(TaskPriority.HIGH);

    private final TaskPriority priority;
}
