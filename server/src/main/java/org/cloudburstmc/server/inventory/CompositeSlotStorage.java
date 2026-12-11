package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.item.ItemStack;

import java.util.Objects;

public final class CompositeSlotStorage implements SlotStorage {

    private final SlotStorage[] children;
    private final int[] offsets;
    private final int size;

    public CompositeSlotStorage(SlotStorage... children) {
        Objects.requireNonNull(children, "children");
        if (children.length == 0) {
            throw new IllegalArgumentException("At least one child storage is required");
        }

        this.children = children.clone();
        this.offsets = new int[children.length + 1];

        long totalSize = 0;
        for (int index = 0; index < this.children.length; index++) {
            SlotStorage child = Objects.requireNonNull(this.children[index], "child");
            totalSize += child.size();
            if (totalSize > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Combined storage size exceeds the slot index range");
            }

            this.offsets[index + 1] = (int) totalSize;
        }

        this.size = (int) totalSize;
    }

    @Override
    public ItemStack get(int slot) {
        int child = this.childIndex(slot);
        return this.children[child].get(slot - this.offsets[child]);
    }

    @Override
    public void set(int slot, ItemStack itemStack) {
        int child = this.childIndex(slot);
        this.children[child].set(slot - this.offsets[child], Objects.requireNonNull(itemStack, "itemStack"));
    }

    @Override
    public int size() {
        return this.size;
    }

    @Override
    public ItemStack[] getContents() {
        ItemStack[] contents = new ItemStack[this.size];
        for (int slot = 0; slot < contents.length; slot++) {
            contents[slot] = this.get(slot);
        }

        return contents;
    }

    private int childIndex(int slot) {
        Objects.checkIndex(slot, this.size);

        int child = 0;
        while (slot >= this.offsets[child + 1]) {
            child++;
        }

        return child;
    }
}
