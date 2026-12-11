package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockFurnaceSlotGroup;

/**
 * Represents an open smelting container view
 * (furnace, blast furnace, or smoker).
 */
public interface FurnaceView extends ContainerView {

    /**
     * Returns the section giving access to the smelting, fuel, and result slots.
     *
     * @return the furnace section
     */
    BlockFurnaceSlotGroup getFurnace();
}
