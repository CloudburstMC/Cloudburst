package org.cloudburstmc.api.inventory;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.inventory.view.StorageView;

/**
 * One player's view of a shared virtual inventory, including their own cursor.
 */
public interface VirtualInventoryScreen extends ContainerScreen, StorageAccess {

    /**
     * Returns the shared inventory viewed by this screen.
     */
    VirtualInventory getInventory();

    @Override
    Component getTitle();

    @Override
    default StorageView getStorage() {
        return this.getInventory().getStorage();
    }

    /**
     * Returns whether this is the player's active screen. Returns false once closing begins.
     */
    boolean isOpen();
}
