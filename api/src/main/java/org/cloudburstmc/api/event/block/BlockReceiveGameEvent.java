package org.cloudburstmc.api.event.block;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.gameevent.GameEvent;

/**
 * Called when a vibration listener, such as a sculk sensor, is about to pick up a game event.
 * The event starts cancelled when the listener would not pick it up, and listeners can change
 * that.
 */
public class BlockReceiveGameEvent extends CancellableBlockEvent {

    private final GameEvent event;
    private final @Nullable Entity entity;

    public BlockReceiveGameEvent(GameEvent event, Block block, @Nullable Entity entity) {
        super(block);
        this.event = event;
        this.entity = entity;
    }

    /**
     * Gets the game event the listener picks up.
     *
     * @return the game event
     */
    public GameEvent getEvent() {
        return this.event;
    }

    /**
     * Gets the entity that caused the game event.
     *
     * @return the entity, or {@code null} when there is none
     */
    public @Nullable Entity getEntity() {
        return this.entity;
    }
}
