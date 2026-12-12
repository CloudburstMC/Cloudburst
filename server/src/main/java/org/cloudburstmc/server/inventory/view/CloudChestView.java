package org.cloudburstmc.server.inventory.view;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.ChestView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.block.component.ChestBlockHandlers;
import org.cloudburstmc.server.blockentity.ChestBlockEntity;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.List;

public class CloudChestView extends CloudBlockStorageView implements ChestView {

    private final ChestBlockEntity chest;
    private final @Nullable ChestBlockEntity pair;
    private final CloudInventory inventory;
    private boolean opened;

    private CloudChestView(CloudPlayer player, Block block, ChestBlockEntity chest, @Nullable ChestBlockEntity pair, CloudInventory inventory) {
        super(pair == null ? InventoryTypes.CHEST : InventoryTypes.DOUBLE_CHEST, player, block, ContainerSlotType.LEVEL_ENTITY, chest, pair == null ? SlotGroupTypes.CHEST : SlotGroupTypes.DOUBLE_CHEST);
        this.chest = chest;
        this.pair = pair;
        this.inventory = inventory;
    }

    public static @Nullable CloudChestView create(CloudPlayer player, Block block) {
        BlockEntity entity = block.getLevel().getBlockEntity(block.getPosition());
        if (entity == null) {
            ChestBlockHandlers.CHEST_ADDED.execute(block);
            entity = block.getLevel().getBlockEntity(block.getPosition());
        }

        if (!(entity instanceof ChestBlockEntity chest) || chest.isBlocked()) {
            return null;
        }

        CloudInventory inventory = chest.getInventoryStorage();
        ChestBlockEntity pair = chest.getPair();
        if (chest.isPaired() && pair == null) {
            return null;
        }

        return new CloudChestView(player, block, chest, pair, inventory);
    }

    @Override
    public ChestBlockEntity getChest() {
        return this.chest;
    }

    @Override
    protected CloudInventory getInventoryStorage() {
        return this.inventory;
    }

    @Override
    protected List<ChestBlockEntity> getTitleTargets() {
        if (this.pair == null) {
            return List.of(this.chest);
        }

        return this.chest.isNorthOrWestOf(this.pair) ? List.of(this.chest, this.pair) : List.of(this.pair, this.chest);
    }

    @Override
    public boolean canOpen() {
        return this.canKeepOpen()
                && this.chest.getPair() == this.pair
                && !this.chest.isBlocked()
                && this.chest.getInventoryStorage() == this.inventory;
    }

    @Override
    public boolean canKeepOpen() {
        return !this.chest.isClosed() && (this.pair == null || !this.pair.isClosed()) && this.isWithinReach();
    }

    @Override
    public void open() {
        super.open();
        this.opened = true;
        this.chest.startOpen(this.player);
        if (this.opened && this.pair != null) {
            this.pair.startOpen(this.player);
        }
    }

    @Override
    protected void onClose() {
        if (this.opened) {
            this.opened = false;
            this.chest.stopOpen(this.player);
            if (this.pair != null) {
                this.pair.stopOpen(this.player);
            }
        }

        super.onClose();
    }
}
