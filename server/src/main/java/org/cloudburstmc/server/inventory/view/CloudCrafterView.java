package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockCrafterSlotGroup;
import org.cloudburstmc.api.inventory.slot.CreatedOutputSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.inventory.view.CrafterView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.CrafterBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.ServerSlotGroupTypes;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for the crafter block container.
 */
public class CloudCrafterView extends CloudBlockInventoryView implements CrafterView {

    private final CrafterBlockEntity crafterEntity;

    public CloudCrafterView(CloudPlayer player, Block block) {
        super(InventoryTypes.CRAFTER, player, block);
        this.crafterEntity = blockEntity(block, CrafterBlockEntity.class);
    }

    public CrafterBlockEntity crafterEntity() {
        return this.crafterEntity;
    }

    public boolean isAvailable() {
        return !this.crafterEntity.isClosed() && this.isWithinReach() && this.block.getLevel().getBlockEntity(this.block.getPosition()) == this.crafterEntity;
    }

    public boolean acceptsItem(ContainerSlotType type, int slot, ItemStack item) {
        return item.isEmpty() || type != ContainerSlotType.LEVEL_ENTITY || slot < 0 || slot >= this.crafterEntity.size() || !this.crafterEntity.isSlotDisabled(slot);
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return crafterEntity.getInventoryStorage();
    }

    @Override
    public BlockCrafterSlotGroup getCrafter() {
        return getSlotsOrThrow(SlotGroupTypes.CRAFTER);
    }

    @Override
    public CreatedOutputSlotGroup getOutputSlot() {
        return getSlotsOrThrow(ServerSlotGroupTypes.CREATED_OUTPUT);
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, crafterEntity));
    }
}
