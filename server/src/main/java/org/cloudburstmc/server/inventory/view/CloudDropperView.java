package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockDropperSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.DropperView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.DropperBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for the dropper block container.
 */
public class CloudDropperView extends CloudBlockInventoryView implements DropperView {

    private final DropperBlockEntity dropperEntity;

    public CloudDropperView(CloudPlayer player, Block block) {
        super(InventoryTypes.DROPPER, player, block);
        this.dropperEntity = blockEntity(block, DropperBlockEntity.class);
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return dropperEntity.getInventoryStorage();
    }

    @Override
    public BlockDropperSlotGroup getDropper() {
        return getSlotsOrThrow(SlotGroupTypes.DROPPER);
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, dropperEntity));
    }
}
