package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryType;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockStorageSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.StorageView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudBlockStorageSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * A view backed by a block's item storage.
 */
public class CloudBlockStorageView extends CloudBlockInventoryView implements StorageView {

    protected final ContainerBlockEntity storageEntity;
    private final ContainerSlotType slotType;
    private final SlotGroupType<BlockStorageSlotGroup> storageSlotGroupType;

    protected CloudBlockStorageView(
            InventoryType<? extends StorageView> type, CloudPlayer player, Block block,
            ContainerSlotType slotType, SlotGroupType<BlockStorageSlotGroup> storageSlotGroupType) {
        this(type, player, block, slotType, blockEntity(block, ContainerBlockEntity.class), storageSlotGroupType);
    }

    protected CloudBlockStorageView(InventoryType<? extends StorageView> type, CloudPlayer player, Block block,
            ContainerSlotType slotType, ContainerBlockEntity storageEntity,
            SlotGroupType<BlockStorageSlotGroup> storageSlotGroupType) {
        super(type, player, block);
        this.storageEntity = storageEntity;
        this.slotType = slotType;
        this.storageSlotGroupType = storageSlotGroupType;
    }

    public static CloudBlockStorageView barrel(CloudPlayer player, Block block) {
        return new CloudBlockStorageView(InventoryTypes.BARREL, player, block, ContainerSlotType.BARREL, SlotGroupTypes.BARREL);
    }

    @Override
    public BlockStorageSlotGroup getStorage() {
        return this.getSlotsOrThrow(this.storageSlotGroupType);
    }

    @Override
    protected CloudInventory getInventoryStorage() {
        return this.storageEntity.getInventoryStorage();
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        CloudBlockStorageSlotGroup storageSlots = new CloudBlockStorageSlotGroup(this.storageSlotGroupType, this.block, this.getInventoryStorage());
        this.addMapping(new SimpleContainerMapping(this.slotType, storageSlots));
    }
}
