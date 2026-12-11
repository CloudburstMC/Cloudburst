package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.CraftingTableSlotGroup;

/**
 * Represents the crafting table container view.
 */
public interface CraftingTableView extends ContainerView {

    /**
     * Returns the 3×3 crafting grid of the crafting table.
     *
     * @return the crafting table slot group
     */
    CraftingTableSlotGroup getCraftingTable();
}
