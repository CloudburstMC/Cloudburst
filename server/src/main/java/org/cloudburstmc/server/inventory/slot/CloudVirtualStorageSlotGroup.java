package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * Storage slots of an in-memory virtual storage.
 */
public class CloudVirtualStorageSlotGroup extends CloudSlotGroup implements StorageSlotGroup {

    public CloudVirtualStorageSlotGroup(SlotGroupType<? extends StorageSlotGroup> slotGroupType, CloudInventory inventoryStorage) {
        super(slotGroupType, inventoryStorage);
    }
}
