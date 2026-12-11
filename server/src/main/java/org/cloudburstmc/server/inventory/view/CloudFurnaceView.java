package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryType;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockFurnaceSlotGroup;
import org.cloudburstmc.api.inventory.view.FurnaceView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.FurnaceBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudFurnaceSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for furnace-like block containers: furnace, blast furnace, and smoker.
 */
public class CloudFurnaceView extends CloudBlockInventoryView implements FurnaceView {

    private final FurnaceBlockEntity furnaceEntity;
    private final ContainerSlotType ingredientSlotType;
    private final CloudFurnaceSlotGroup furnaceSlots;

    private CloudFurnaceView(InventoryType<FurnaceView> type, CloudPlayer player, Block block, ContainerSlotType ingredientSlotType) {
        super(type, player, block);
        this.furnaceEntity = blockEntity(block, FurnaceBlockEntity.class);
        this.furnaceSlots = new CloudFurnaceSlotGroup(this.furnaceEntity);
        this.ingredientSlotType = ingredientSlotType;
    }

    public static CloudFurnaceView furnace(CloudPlayer player, Block block) {
        return new CloudFurnaceView(InventoryTypes.FURNACE, player, block, ContainerSlotType.FURNACE_INGREDIENT);
    }

    public static CloudFurnaceView blastFurnace(CloudPlayer player, Block block) {
        return new CloudFurnaceView(InventoryTypes.BLAST_FURNACE, player, block, ContainerSlotType.BLAST_FURNACE_INGREDIENT);
    }

    public static CloudFurnaceView smoker(CloudPlayer player, Block block) {
        return new CloudFurnaceView(InventoryTypes.SMOKER, player, block, ContainerSlotType.SMOKER_INGREDIENT);
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return this.furnaceEntity.getInventoryStorage();
    }

    @Override
    public void open() {
        if (this.furnaceEntity.hasCustomName()) {
            this.player.getLevel().sendBlockEntityUpdate(this.furnaceEntity, this.player);
        }
        super.open();
        this.furnaceEntity.sendProgress(this.player);
    }

    public FurnaceBlockEntity furnaceEntity() {
        return this.furnaceEntity;
    }

    @Override
    public BlockFurnaceSlotGroup getFurnace() {
        return this.furnaceSlots;
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.mapSlot(this.ingredientSlotType, FurnaceBlockEntity.INGREDIENT_SLOT);
        this.mapSlot(ContainerSlotType.FURNACE_FUEL, FurnaceBlockEntity.FUEL_SLOT);
        this.mapSlot(ContainerSlotType.FURNACE_RESULT, FurnaceBlockEntity.RESULT_SLOT);
    }

    private void mapSlot(ContainerSlotType type, int slot) {
        this.addMapping(new ContainerMapping(type, this.furnaceSlots, slot, 1, 0));
    }
}
