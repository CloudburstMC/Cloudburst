package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.CartographySlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.inventory.CloudInventory;

public class CloudCartographySlotGroup extends CloudSlotGroup implements CartographySlotGroup {

    private final Runnable inputChanged;

    public CloudCartographySlotGroup(CloudInventory inventoryStorage, Runnable inputChanged) {
        super(SlotGroupTypes.CARTOGRAPHY, inventoryStorage);
        this.inputChanged = inputChanged;
    }

    @Override
    public void setItem(int slot, ItemStack item) {
        super.setItem(slot, item);
        if (slot < 2) {
            CloudInventory.afterSlotWrites(this.inputChanged);
        }
    }

    @Override
    public ItemStack getInput() {
        return getItem(0);
    }

    @Override
    public void setInput(ItemStack item) {
        setItem(0, item);
    }

    @Override
    public ItemStack getAdditional() {
        return getItem(1);
    }

    @Override
    public void setAdditional(ItemStack item) {
        setItem(1, item);
    }

    @Override
    public ItemStack getResult() {
        return getItem(2);
    }

    @Override
    public void setResult(ItemStack item) {
        setItem(2, item);
    }
}
