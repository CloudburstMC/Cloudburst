package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.CursorAccess;
import org.cloudburstmc.api.inventory.InventoryView;
import org.cloudburstmc.api.inventory.slot.ArmorSlotGroup;
import org.cloudburstmc.api.inventory.slot.CraftingSlotGroup;
import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;

/**
 * The player's own inventory window, including the main inventory, 2×2 crafting grid,
 * armor, offhand, and cursor slots.
 *
 * @see ContainerView
 * @see CursorAccess
 */
public interface PlayerInventoryView extends InventoryView, CursorAccess {

    /**
     * Returns the player's main 36-slot inventory.
     *
     * @return the main inventory slot group
     */
    PlayerInventorySlotGroup getInventory();

    /**
     * Returns the player's 2×2 crafting grid.
     *
     * @return the crafting slot group
     */
    CraftingSlotGroup getCraftingGrid();

    /**
     * Returns the player's armor slots.
     *
     * @return the armor slot group
     */
    ArmorSlotGroup getArmor();

    /**
     * Returns the player's offhand slot.
     *
     * @return the offhand slot group
     */
    OffhandSlotGroup getOffhand();
}
