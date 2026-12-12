package org.cloudburstmc.server.inventory.view;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.EnderChestSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.EnderChestView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.EnderChestBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudEnderChestSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.List;

public class CloudEnderChestView extends CloudBlockInventoryView implements EnderChestView {

    private final EnderChestBlockEntity chest;
    private final CloudEnderChestSlotGroup enderChest;
    private boolean opened;

    private CloudEnderChestView(CloudPlayer player, Block block, EnderChestBlockEntity chest) {
        super(InventoryTypes.ENDER_CHEST, player, block);
        this.chest = chest;
        this.enderChest = new CloudEnderChestSlotGroup(player);
    }

    public static @Nullable CloudEnderChestView create(CloudPlayer player, Block block) {
        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof EnderChestBlockEntity chest) || chest.isBlocked()) {
            return null;
        }

        return new CloudEnderChestView(player, block, chest);
    }

    @Override
    public EnderChestBlockEntity getChest() {
        return this.chest;
    }

    @Override
    public EnderChestSlotGroup getEnderChest() {
        return this.getSlotsOrThrow(SlotGroupTypes.ENDER_CHEST);
    }

    @Override
    public boolean canOpen() {
        return this.canKeepOpen() && !this.chest.isBlocked();
    }

    @Override
    public boolean canKeepOpen() {
        return !this.chest.isClosed() && this.isWithinReach();
    }

    @Override
    public void open() {
        super.open();
        this.opened = true;
        this.chest.startOpen(this.player);
    }

    @Override
    protected void onClose() {
        if (this.opened) {
            this.opened = false;
            this.chest.stopOpen(this.player);
        }

        super.onClose();
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return this.enderChest.getInventoryStorage();
    }

    @Override
    protected List<EnderChestBlockEntity> getTitleTargets() {
        return List.of(this.chest);
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, this.enderChest));
    }
}
