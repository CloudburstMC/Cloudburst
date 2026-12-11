package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockBrewingStandSlotGroup;
import org.cloudburstmc.api.inventory.view.BrewingStandView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.blockentity.BrewingStandBlockEntity;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudBrewingStandSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for the brewing stand block container.
 */
public class CloudBrewingView extends CloudBlockInventoryView implements BrewingStandView {

    private final BrewingStandBlockEntity brewingEntity;
    private final CloudBrewingStandSlotGroup brewingSlots;

    public CloudBrewingView(CloudPlayer player, Block block) {
        super(InventoryTypes.BREWING_STAND, player, block);
        this.brewingEntity = blockEntity(block, BrewingStandBlockEntity.class);
        this.brewingSlots = new CloudBrewingStandSlotGroup(this.brewingEntity);
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return brewingEntity.getInventoryStorage();
    }

    @Override
    public BlockBrewingStandSlotGroup getBrewingStand() {
        return this.brewingSlots;
    }

    @Override
    public void open() {
        if (this.brewingEntity.hasCustomName()) {
            this.player.getLevel().sendBlockEntityUpdate(this.brewingEntity, this.player);
        }
        super.open();
        this.brewingEntity.sendProgress(this.player);
    }

    public boolean acceptsItem(ContainerSlotType type, int slot, ItemStack item) {
        return switch (type) {
            case BREWING_INPUT, BREWING_RESULT, BREWING_FUEL -> this.brewingEntity.acceptsItem(this.resolveInventorySlot(type, slot), item);
            default -> true;
        };
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new ContainerMapping(ContainerSlotType.BREWING_INPUT, this.brewingSlots, BrewingStandBlockEntity.INGREDIENT_SLOT, 1, 0));
        this.addMapping(new ContainerMapping(ContainerSlotType.BREWING_RESULT, this.brewingSlots, BrewingStandBlockEntity.FIRST_BOTTLE_SLOT, BrewingStandBlockEntity.BOTTLE_COUNT, 0));
        this.addMapping(new ContainerMapping(ContainerSlotType.BREWING_FUEL, this.brewingSlots, BrewingStandBlockEntity.FUEL_SLOT, 1, 0));
    }
}
