package org.cloudburstmc.api.level.gameevent;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.entity.Entity;

/**
 * Describes what caused a game event.
 *
 * @param sourceEntity  the entity that caused the event, or {@code null}
 * @param affectedState the block state involved in the event, or {@code null}
 */
public record GameEventContext(@Nullable Entity sourceEntity, @Nullable BlockState affectedState) {

    /**
     * A context with no source entity and no affected block state.
     */
    public static final GameEventContext EMPTY = new GameEventContext(null, null);

    /**
     * Creates a context caused by an entity.
     *
     * @param sourceEntity the entity that caused the event, or {@code null}
     * @return the context
     */
    public static GameEventContext of(@Nullable Entity sourceEntity) {
        return new GameEventContext(sourceEntity, null);
    }

    /**
     * Creates a context that involves a block state.
     *
     * @param affectedState the block state involved in the event, or {@code null}
     * @return the context
     */
    public static GameEventContext of(@Nullable BlockState affectedState) {
        return new GameEventContext(null, affectedState);
    }

    /**
     * Creates a context caused by an entity that involves a block state.
     *
     * @param sourceEntity  the entity that caused the event, or {@code null}
     * @param affectedState the block state involved in the event, or {@code null}
     * @return the context
     */
    public static GameEventContext of(@Nullable Entity sourceEntity, @Nullable BlockState affectedState) {
        return new GameEventContext(sourceEntity, affectedState);
    }
}
