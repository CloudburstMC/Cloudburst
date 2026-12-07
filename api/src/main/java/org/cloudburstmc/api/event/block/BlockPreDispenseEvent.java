package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Called when a dispenser or dropper has picked the slot it dispenses from, before the item is
 * dispensed. Cancelling it dispenses nothing.
 */
public class BlockPreDispenseEvent extends CancellableBlockEvent {

    private final ItemStack itemStack;
    private final int slot;

    public BlockPreDispenseEvent(Block block, ItemStack itemStack, int slot) {
        super(block);
        this.itemStack = itemStack;
        this.slot = slot;
    }

    /**
     * Gets the stack in the picked slot.
     *
     * @return the stack
     */
    public ItemStack getItemStack() {
        return this.itemStack;
    }

    /**
     * Gets the picked slot.
     *
     * @return the slot index
     */
    public int getSlot() {
        return this.slot;
    }
}
