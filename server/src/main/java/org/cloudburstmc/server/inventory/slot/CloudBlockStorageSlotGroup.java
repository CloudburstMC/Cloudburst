package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.inventory.slot.BlockStorageSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.server.inventory.CloudInventory;

public class CloudBlockStorageSlotGroup extends CloudSlotGroup implements BlockStorageSlotGroup {

    private final Block block;

    public CloudBlockStorageSlotGroup(SlotGroupType<BlockStorageSlotGroup> slotGroupType, Block block, CloudInventory inventoryStorage) {
        super(slotGroupType, inventoryStorage);
        this.block = block;
    }

    @Override
    public Block getBlock() {
        return this.block;
    }

    @Override
    public BlockEntity getBlockEntity() {
        return this.block.getLevel().getBlockEntity(this.block.getPosition());
    }
}
