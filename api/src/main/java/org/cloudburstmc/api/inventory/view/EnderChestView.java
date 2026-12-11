package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.blockentity.EnderChest;
import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.EnderChestSlotGroup;

/**
 * A view for the player's personal ender inventory.
 */
public interface EnderChestView extends ContainerView {

    /**
     * Returns the block used to open this view.
     */
    EnderChest getChest();

    /**
     * Returns the player's 27-slot ender inventory.
     */
    EnderChestSlotGroup getEnderChest();
}
