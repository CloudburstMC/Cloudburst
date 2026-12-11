package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockDispenserSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.DispenserView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.DispenserBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for the dispenser block container.
 */
public class CloudDispenserView extends CloudBlockInventoryView implements DispenserView {

    private final DispenserBlockEntity dispenserEntity;

    public CloudDispenserView(CloudPlayer player, Block block) {
        super(InventoryTypes.DISPENSER, player, block);
        this.dispenserEntity = blockEntity(block, DispenserBlockEntity.class);
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return dispenserEntity.getInventoryStorage();
    }

    @Override
    public BlockDispenserSlotGroup getDispenser() {
        return getSlotsOrThrow(SlotGroupTypes.DISPENSER);
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, dispenserEntity));
    }
}
