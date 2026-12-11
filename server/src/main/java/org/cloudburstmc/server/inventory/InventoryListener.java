package org.cloudburstmc.server.inventory;

/**
 * Listener for slot change notifications on a {@link InventoryStorage}.
 */
public interface InventoryListener {

    void onInventoryAdded(InventoryStorage inventory);

    void onInventoryRemoved(InventoryStorage inventory);

    void onInventorySlotChange(InventoryStorage inventory, int slot);

    void onInventoryContentsChange(InventoryStorage inventory);

    void onInventoryDataChange(InventoryStorage inventory, int property, int value);
}
