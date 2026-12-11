package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.item.ItemStack;

/**
 * The item held on the player's cursor while interacting with an inventory window.
 */
public interface CursorSlotGroup extends PlayerSlotGroup {

    /**
     * Returns the cursor item, or an empty stack.
     */
    ItemStack getCursor();

    /**
     * Sets the cursor item. An empty stack clears it.
     */
    void setCursor(ItemStack itemStack);
}
