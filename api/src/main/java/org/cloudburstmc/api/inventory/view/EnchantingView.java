package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.EnchantingSlotGroup;

/**
 * Represents an open enchanting table view.
 */
public interface EnchantingView extends ContainerView {

    /**
     * @return the enchanting table associated with this view
     */
    Block getBlock();

    /**
     * Returns the section giving access to the item-to-enchant and reagent slots.
     *
     * @return the enchanting table section
     */
    EnchantingSlotGroup getEnchanting();
}
