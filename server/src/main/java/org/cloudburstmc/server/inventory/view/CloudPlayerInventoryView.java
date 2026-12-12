package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.*;
import org.cloudburstmc.api.inventory.view.PlayerInventoryView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.protocol.bedrock.packet.ContainerOpenPacket;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.mapping.LimitedContainerMapping;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudCraftingSlotGroup;
import org.cloudburstmc.server.inventory.slot.CloudCreatedOutputSlotGroup;
import org.cloudburstmc.server.inventory.slot.CloudCursorSlotGroup;
import org.cloudburstmc.server.inventory.slot.CloudPlayerInventorySlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View implementation for the player's own inventory view: includes the 2×2 crafting grid,
 * armor slots, cursor, and the full 36-slot player inventory.
 */
public class CloudPlayerInventoryView extends CloudInventoryView implements PlayerInventoryView {

    private final CloudCursorSlotGroup cursor;
    private final CloudCraftingSlotGroup craftingGrid;

    public CloudPlayerInventoryView(CloudPlayer player) {
        super(InventoryTypes.INVENTORY, player);
        this.cursor = new CloudCursorSlotGroup(player);
        this.craftingGrid = new CloudCraftingSlotGroup(player);
    }

    @Override
    public void open() {
        ContainerOpenPacket packet = new ContainerOpenPacket();
        packet.setType(ContainerType.INVENTORY);
        packet.setUniqueEntityId(-1);
        packet.setBlockPosition(this.player.getPosition().toInt());
        this.openWindow(packet);
        this.player.getInventoryManager().sendAllInventories();
    }

    @Override
    protected void setupMappings() {
        CloudPlayerInventorySlotGroup inventorySlots = (CloudPlayerInventorySlotGroup) this.player.getInventory();
        this.addMapping(SimpleContainerMapping.forPlayerInventory(inventorySlots));
        this.addMapping(new LimitedContainerMapping(ContainerSlotType.HOTBAR, inventorySlots, 9));
        this.addMapping(new LimitedContainerMapping(ContainerSlotType.HOTBAR_AND_INVENTORY, inventorySlots, 36));
        this.addMapping(new UIContainerMapping(ContainerSlotType.CURSOR, this.cursor));
        this.addMapping(new ContainerMapping(ContainerSlotType.CREATED_OUTPUT, new CloudCreatedOutputSlotGroup(this.player), 1, -50));
        this.addMapping(new ContainerMapping(ContainerSlotType.CRAFTING_INPUT, this.craftingGrid, 4, -28));
        this.addMapping(SimpleContainerMapping.forArmor(this.player.getArmor()));
        this.addMapping(ContainerMapping.forOffhand(this.player.getOffhand()));
    }

    @Override
    protected void onClose() {
        this.returnItems(this.craftingGrid);
    }

    @Override
    public PlayerInventorySlotGroup getInventory() {
        return getSlotsOrThrow(SlotGroupTypes.INVENTORY);
    }

    @Override
    public CraftingSlotGroup getCraftingGrid() {
        return craftingGrid;
    }

    @Override
    public ArmorSlotGroup getArmor() {
        return player.getArmor();
    }

    @Override
    public OffhandSlotGroup getOffhand() {
        return player.getOffhand();
    }

    @Override
    public CursorSlotGroup getCursor() {
        return getSlotsOrThrow(SlotGroupTypes.CURSOR);
    }
}
