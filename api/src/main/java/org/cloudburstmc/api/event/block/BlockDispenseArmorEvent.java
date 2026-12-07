package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * Called when a dispenser is about to equip an entity with an item, such as armor on a mob.
 */
public class BlockDispenseArmorEvent extends BlockDispenseEvent {

    private final Entity target;

    public BlockDispenseArmorEvent(Block block, ItemStack item, Entity target) {
        super(block, item, Vector3f.ZERO);
        this.target = target;
    }

    /**
     * Gets the entity the item goes on.
     *
     * @return the target entity
     */
    public Entity getTargetEntity() {
        return this.target;
    }
}
