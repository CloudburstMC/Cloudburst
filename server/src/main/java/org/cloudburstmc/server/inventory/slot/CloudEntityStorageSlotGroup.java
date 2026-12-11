package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;
import org.cloudburstmc.server.inventory.CloudInventory;

public class CloudEntityStorageSlotGroup extends CloudSlotGroup implements StorageSlotGroup {

    public CloudEntityStorageSlotGroup(CloudInventory inventoryStorage) {
        super(SlotGroupTypes.ENTITY_STORAGE, inventoryStorage);
    }
}
