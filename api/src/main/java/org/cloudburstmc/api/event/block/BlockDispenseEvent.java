package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * Called when a dispenser or dropper is about to dispense an item.
 */
public class BlockDispenseEvent extends CancellableBlockEvent {

    private ItemStack item;
    private Vector3f velocity;

    public BlockDispenseEvent(Block block, ItemStack item, Vector3f velocity) {
        super(block);
        this.item = item;
        this.velocity = velocity;
    }

    /**
     * Gets the item about to be dispensed.
     *
     * @return the item
     */
    public ItemStack getItem() {
        return this.item;
    }

    /**
     * Changes the item to dispense. An item of another kind is dispensed the way that kind is.
     *
     * @param item the new item
     */
    public void setItem(ItemStack item) {
        this.item = item;
    }

    /**
     * Gets the velocity of the dispense. Its meaning depends on what is dispensed: the motion of
     * an item or projectile, the point where a vehicle or primed TNT appears, the block a bucket
     * or tool acts on, or zero when nothing moves.
     *
     * @return the velocity
     */
    public Vector3f getVelocity() {
        return this.velocity;
    }

    /**
     * Changes the velocity of the dispense.
     *
     * @param velocity the new velocity
     */
    public void setVelocity(Vector3f velocity) {
        this.velocity = velocity;
    }
}
