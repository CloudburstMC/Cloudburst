package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.StorageAccess;
import org.cloudburstmc.api.inventory.slot.BlockStorageSlotGroup;

/**
 * Represents an open storage container view
 * (chest, barrel, or shulker box).
 *
 * <p>The storage slots provide access to the backing block and block entity.</p>
 */
public interface StorageView extends ContainerView, StorageAccess {

    /**
     * Returns the storage section of this container.
     *
     * @return the block-backed storage section (never {@code null})
     */
    @Override
    BlockStorageSlotGroup getStorage();
}
