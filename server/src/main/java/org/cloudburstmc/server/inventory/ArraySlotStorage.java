package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.item.ItemStack;

import java.util.Arrays;
import java.util.Objects;

public class ArraySlotStorage implements SlotStorage {

    private final ItemStack[] slots;

    public ArraySlotStorage(int size) {
        if (size < 0) {
            throw new IllegalArgumentException("Storage size must be non-negative");
        }

        this.slots = new ItemStack[size];
        Arrays.fill(this.slots, ItemStack.EMPTY);
    }

    @Override
    public ItemStack get(int slot) {
        return this.slots[slot];
    }

    @Override
    public void set(int slot, ItemStack itemStack) {
        this.slots[slot] = Objects.requireNonNull(itemStack, "itemStack");
    }

    @Override
    public int size() {
        return this.slots.length;
    }

    @Override
    public ItemStack[] getContents() {
        return Arrays.copyOf(this.slots, this.slots.length);
    }
}
