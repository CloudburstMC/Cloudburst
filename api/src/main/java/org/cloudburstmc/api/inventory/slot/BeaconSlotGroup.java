package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.item.ItemStack;

/**
 * The payment slot in a beacon view.
 */
public interface BeaconSlotGroup extends SlotGroup {

    /**
     * Returns the payment item, or an empty stack.
     */
    ItemStack getPayment();

    /**
     * Sets the payment item.
     *
     * @param item the payment item, or an empty stack to clear the slot
     */
    void setPayment(ItemStack item);
}
