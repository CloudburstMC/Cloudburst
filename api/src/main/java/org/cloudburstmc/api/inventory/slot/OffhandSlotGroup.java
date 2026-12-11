package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.item.ItemStack;

/**
 * An entity's offhand slot.
 */
public interface OffhandSlotGroup extends EntitySlotGroup {

    /**
     * Returns the offhand item, or an empty stack.
     */
    ItemStack getOffhandItem();

    /**
     * Sets the offhand item. An empty stack clears it.
     */
    void setOffhandItem(ItemStack item);
}
