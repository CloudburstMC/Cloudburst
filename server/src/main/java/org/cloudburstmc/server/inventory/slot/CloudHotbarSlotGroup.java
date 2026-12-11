package org.cloudburstmc.server.inventory.slot;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.cloudburstmc.api.inventory.slot.HotbarSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Slot group implementation for the 9-slot hotbar (slots 0–8 of the player inventory storage).
 * Implements {@link org.cloudburstmc.api.inventory.slot.SelectedSlotAccess} for selected-item tracking.
 */
public class CloudHotbarSlotGroup extends CloudPlayerSlotGroup implements HotbarSlotGroup {

    public CloudHotbarSlotGroup(CloudPlayer player) {
        super(SlotGroupTypes.HOTBAR, player, player.getInventoryStorage(), 9, 0);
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
