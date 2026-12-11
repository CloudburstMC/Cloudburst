package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockHopperSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.HopperView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.HopperBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for the hopper block container.
 */
public class CloudHopperView extends CloudBlockInventoryView implements HopperView {

    private final HopperBlockEntity hopperEntity;

    public CloudHopperView(CloudPlayer player, Block block) {
        super(InventoryTypes.HOPPER, player, block);
        this.hopperEntity = blockEntity(block, HopperBlockEntity.class);
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return hopperEntity.getInventoryStorage();
    }

    @Override
    public BlockHopperSlotGroup getHopper() {
        return getSlotsOrThrow(SlotGroupTypes.HOPPER);
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, hopperEntity));
    }
}
