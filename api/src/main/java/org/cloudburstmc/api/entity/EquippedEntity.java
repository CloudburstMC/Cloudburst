package org.cloudburstmc.api.entity;

import org.cloudburstmc.api.inventory.slot.ArmorSlotGroup;
import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;
import org.cloudburstmc.api.item.ItemStack;

/**
 * A living entity that can carry items in its hands and armor slots.
 */
public interface EquippedEntity extends LivingEntity {

    /**
     * Returns the live view of this entity's armor slots.
     */
    ArmorSlotGroup getArmor();

    /**
     * Returns the main-hand item, or {@link ItemStack#EMPTY} when unoccupied.
     */
    ItemStack getMainHandItem();

    /**
     * Replaces the item held in the main hand.
     *
     * @param item held item, or {@link ItemStack#EMPTY} to clear the hand
     */
    void setMainHandItem(ItemStack item);

    /**
     * Returns the live view of this entity's offhand slot.
     */
    OffhandSlotGroup getOffhand();
}
