package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;

import java.util.Objects;

/**
 * Called before an entity enters a block that stores it.
 * Cancellation prevents storage and removal of the entity.
 */
public class EntityEnterBlockEvent extends CancellableEntityEvent {

    private final Block block;

    /**
     * @param entity the entity entering the block
     * @param block  the destination
     */
    public EntityEnterBlockEvent(Entity entity, Block block) {
        this.entity = Objects.requireNonNull(entity, "entity");
        this.block = Objects.requireNonNull(block, "block");
    }

    /**
     * @return the destination block
     */
    public Block getBlock() {
        return this.block;
    }
}
