package org.cloudburstmc.server.inventory.slot;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Slot group implementation for the full 36-slot player inventory.
 * Implements {@link org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup} and
 * {@link org.cloudburstmc.api.inventory.slot.SelectedSlotAccess}.
 */
public class CloudPlayerInventorySlotGroup extends CloudPlayerSlotGroup implements PlayerInventorySlotGroup {

    public CloudPlayerInventorySlotGroup(CloudPlayer holder, CloudInventory inventoryStorage) {
        super(SlotGroupTypes.INVENTORY, holder, inventoryStorage);
    }

    @Override
    @NonNull
    public ItemStack getSelectedItem() {
        return this.getItem(holder.getSelectedHotbarSlot());
    }

    @Override
    public void setSelectedItem(ItemStack item) {
        this.setItem(holder.getSelectedHotbarSlot(), item);
    }

    @Override
    public int getSelectedSlot() {
        return holder.getSelectedHotbarSlot();
    }

    @Override
    public void setSelectedSlot(int slot) {
        holder.setSelectedHotbarSlot(slot);
    }
}
