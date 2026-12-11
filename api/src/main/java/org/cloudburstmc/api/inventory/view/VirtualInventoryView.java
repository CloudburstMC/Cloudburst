package org.cloudburstmc.api.inventory.view;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.StorageAccess;
import org.cloudburstmc.api.inventory.VirtualInventory;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;

/**
 * One player's view of a shared virtual inventory, including their own cursor.
 */
public interface VirtualInventoryView extends ContainerView, StorageAccess {

    /**
     * Returns the shared inventory viewed by this view.
     */
    VirtualInventory getInventory();

    @Override
    Component getTitle();

    @Override
    default StorageSlotGroup getStorage() {
        return this.getInventory().getStorage();
    }

    /**
     * Returns whether this is the player's active view. Returns false once closing begins.
     */
    boolean isOpen();
}
