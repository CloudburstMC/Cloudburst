package org.cloudburstmc.api.inventory;

import org.cloudburstmc.api.inventory.view.StorageView;

/**
 * Provides access to storage slots without requiring a particular screen or backing block.
 */
public interface StorageAccess {

    /**
     * Returns the storage slots.
     */
    StorageView getStorage();
}
