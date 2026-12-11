package org.cloudburstmc.api.entity.vehicle;

import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;

/**
 * A minecart with persistent item storage.
 */
public interface ContainerMinecart extends Minecart {

    /**
     * Returns the live view of this minecart's storage.
     */
    StorageSlotGroup getInventory();
}
