package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * A concrete, general-purpose slot group backed by a {@link CloudInventory} slice.
 * Used wherever a named slot group type with any view class is needed.
 */
public class CloudSimpleSlotGroup extends CloudSlotGroup {

    public CloudSimpleSlotGroup(SlotGroupType<?> type, CloudInventory inventoryStorage) {
        super(type, inventoryStorage);
    }

    public CloudSimpleSlotGroup(SlotGroupType<?> type, CloudInventory inventoryStorage, int size, int offset) {
        super(type, inventoryStorage, size, offset);
    }
}
