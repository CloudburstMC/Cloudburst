package org.cloudburstmc.api.inventory;

import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;

/**
 * A container window that includes the player's main inventory and cursor slots.
 *
 * <p>The {@link #getPlayerInventory()} and {@link #getCursor()} slot groups are always present
 * in any {@code ContainerView}, making them accessible without a slot group lookup.</p>
 *
 * @see InventoryView
 * @see CursorAccess
 */
public interface ContainerView extends InventoryView, CursorAccess {

    /**
     * Returns the player's main 36-slot inventory section embedded in this container view.
     *
     * <p>Returns the same object as {@link org.cloudburstmc.api.player.Player#getInventory()}.</p>
     *
     * @return the player's 36-slot main inventory
     */
    PlayerInventorySlotGroup getPlayerInventory();
}
