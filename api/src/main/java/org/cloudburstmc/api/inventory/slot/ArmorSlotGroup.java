package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.item.ItemStack;

/**
 * An entity's armor slots, ordered helmet, chestplate, leggings, and boots.
 */
public interface ArmorSlotGroup extends EntitySlotGroup {

    /**
     * Returns the helmet, or an empty stack.
     */
    ItemStack getHelmet();

    /**
     * Sets the helmet. An empty stack clears the slot.
     */
    void setHelmet(ItemStack helmet);

    /**
     * Returns the chestplate, or an empty stack.
     */
    ItemStack getChestplate();

    /**
     * Sets the chestplate. An empty stack clears the slot.
     */
    void setChestplate(ItemStack chestplate);

    /**
     * Returns the leggings, or an empty stack.
     */
    ItemStack getLeggings();

    /**
     * Sets the leggings. An empty stack clears the slot.
     */
    void setLeggings(ItemStack leggings);

    /**
     * Returns the boots, or an empty stack.
     */
    ItemStack getBoots();

    /**
     * Sets the boots. An empty stack clears the slot.
     */
    void setBoots(ItemStack boots);
}
