package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.item.ItemStack;

/**
 * Fixed-size slots containing non-null item stacks.
 */
public interface SlotStorage {

    ItemStack get(int slot);

    void set(int slot, ItemStack itemStack);

    int size();

    /**
     * Returns an independent snapshot in slot order.
     */
    ItemStack[] getContents();
}
