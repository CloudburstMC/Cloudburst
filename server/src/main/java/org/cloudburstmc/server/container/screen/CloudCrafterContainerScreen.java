package org.cloudburstmc.server.container.screen;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.CrafterScreen;
import org.cloudburstmc.api.inventory.ScreenTypes;
import org.cloudburstmc.api.inventory.view.BlockCrafterView;
import org.cloudburstmc.api.inventory.view.CreatedOutputView;
import org.cloudburstmc.api.inventory.view.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.CrafterBlockEntity;
import org.cloudburstmc.server.container.Container;
import org.cloudburstmc.server.container.ServerSlotGroupTypes;
import org.cloudburstmc.server.container.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Screen implementation for the crafter block container.
 */
public class CloudCrafterContainerScreen extends CloudBlockContainerScreen implements CrafterScreen {

    private final CrafterBlockEntity crafterEntity;

    public CloudCrafterContainerScreen(CloudPlayer player, Block block) {
        super(ScreenTypes.CRAFTER, player, block);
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
    protected Container getStorageContainer() {
        return crafterEntity.getContainer();
    }

    @Override
    public BlockCrafterView getCrafter() {
        return getSlotsOrThrow(SlotGroupTypes.CRAFTER);
    }

    @Override
    public CreatedOutputView getOutputSlot() {
        return getSlotsOrThrow(ServerSlotGroupTypes.CREATED_OUTPUT);
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new SimpleContainerMapping(ContainerSlotType.LEVEL_ENTITY, crafterEntity));
    }
}
