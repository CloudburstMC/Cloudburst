package org.cloudburstmc.api.inventory;

import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;

/**
 * Provides access to storage slots without requiring a particular view or backing block.
 */
public interface StorageAccess {

    /**
     * Returns the storage slots.
     */
    StorageSlotGroup getStorage();
}
