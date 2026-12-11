package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * Slot group implementation for the single offhand slot, backed by an entity's offhand storage.
 */
public class CloudOffhandSlotGroup extends CloudEntitySlotGroup implements OffhandSlotGroup {

    public CloudOffhandSlotGroup(CloudEntity holder, CloudInventory inventoryStorage) {
        super(SlotGroupTypes.OFFHAND, holder, inventoryStorage);
    }

    @Override
    public ItemStack getOffhandItem() {
        return getItem(0);
    }

    @Override
    public void setOffhandItem(ItemStack item) {
        setItem(0, item);
    }
}
