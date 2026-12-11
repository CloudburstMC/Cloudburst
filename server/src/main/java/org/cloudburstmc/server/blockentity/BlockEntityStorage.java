package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.jspecify.annotations.Nullable;

/**
 * The item storage of a container block entity. Every slot change tells the block entity that
 * its contents changed.
 */
public class BlockEntityStorage extends CloudInventory {

    private @Nullable ContainerBlockEntity owner;

    public BlockEntityStorage(int size) {
        super(size);
    }

    public BlockEntityStorage(int size, int maxStackSize) {
        super(size, maxStackSize);
    }

    void bind(ContainerBlockEntity owner) {
        this.owner = owner;
    }

    @Override
    protected void onSlotChange(int index, ItemStack old) {
        if (this.owner != null && !this.owner.isClosed()) {
            this.owner.slotChanged(index);
        }
        super.onSlotChange(index, old);
    }
}
