package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.ArmorSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * Slot group implementation for the 4-slot armor view, backed by an entity's armor storage.
 */
public class CloudArmorSlotGroup extends CloudEntitySlotGroup implements ArmorSlotGroup {

    public CloudArmorSlotGroup(CloudEntity entity, CloudInventory inventoryStorage) {
        super(SlotGroupTypes.ARMOR, entity, inventoryStorage);
    }

    @Override
    public ItemStack getHelmet() {
        return getItem(0);
    }

    @Override
    public void setHelmet(ItemStack helmet) {
        setItem(0, helmet);
    }

    @Override
    public ItemStack getChestplate() {
        return getItem(1);
    }

    @Override
    public void setChestplate(ItemStack chestplate) {
        setItem(1, chestplate);
    }

    @Override
    public ItemStack getLeggings() {
        return getItem(2);
    }

    @Override
    public void setLeggings(ItemStack leggings) {
        setItem(2, leggings);
    }

    @Override
    public ItemStack getBoots() {
        return getItem(3);
    }

    @Override
    public void setBoots(ItemStack boots) {
        setItem(3, boots);
    }
}
