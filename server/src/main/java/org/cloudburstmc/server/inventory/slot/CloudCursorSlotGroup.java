package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.CursorSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Slot group implementation for the single cursor slot, backed by a per-player storage.
 */
public class CloudCursorSlotGroup extends CloudPlayerSlotGroup implements CursorSlotGroup {

    public CloudCursorSlotGroup(CloudPlayer holder) {
        super(SlotGroupTypes.CURSOR, holder, new CloudInventory(1));
    }

    @Override
    public ItemStack getCursor() {
        return inventoryStorage.getItem(0);
    }

    @Override
    public void setCursor(ItemStack itemStack) {
        this.inventoryStorage.setItem(0, itemStack);
    }
}
