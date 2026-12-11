package org.cloudburstmc.api.inventory;

import org.cloudburstmc.api.inventory.slot.CursorSlotGroup;
import org.cloudburstmc.api.inventory.view.PlayerInventoryView;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Access to the player's cursor item in a {@link ContainerView} or {@link PlayerInventoryView}.
 */
public interface CursorAccess {

    /**
     * Returns the player's cursor slot group.
     *
     * @return the cursor slot group
     */
    CursorSlotGroup getCursor();

    /**
     * Returns the item currently held on the player's mouse cursor.
     *
     * @return the cursor item
     */
    default ItemStack getCursorItem() {
        return getCursor().getCursor();
    }

    /**
     * Sets the item currently held on the player's mouse cursor.
     *
     * @param item the item to place on the cursor
     */
    default void setCursorItem(ItemStack item) {
        getCursor().setCursor(item);
    }
}
