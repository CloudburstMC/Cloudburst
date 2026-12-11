package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.InventoryType;
import org.cloudburstmc.api.inventory.slot.CursorSlotGroup;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.mapping.LimitedContainerMapping;
import org.cloudburstmc.server.inventory.mapping.SimpleContainerMapping;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudCreatedOutputSlotGroup;
import org.cloudburstmc.server.inventory.slot.CloudCursorSlotGroup;
import org.cloudburstmc.server.inventory.slot.CloudPlayerInventorySlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Base view implementation for all open-container views. Extends {@link CloudInventoryView}
 * with cursor and full player-inventory mappings shared by every container the player opens.
 */
public class CloudContainerView extends CloudInventoryView implements ContainerView {

    private static final int CREATED_OUTPUT_PROTOCOL_SLOT = 50;

    protected final CloudCursorSlotGroup cursor;

    public CloudContainerView(InventoryType<?> type, CloudPlayer player) {
        super(type, player);
        this.cursor = new CloudCursorSlotGroup(player);
    }

    @Override
    public PlayerInventorySlotGroup getPlayerInventory() {
        return getSlotsOrThrow(SlotGroupTypes.INVENTORY);
    }

    @Override
    public CursorSlotGroup getCursor() {
        return getSlotsOrThrow(SlotGroupTypes.CURSOR);
    }

    @Override
    protected void setupMappings() {
        CloudPlayerInventorySlotGroup inventorySlots = (CloudPlayerInventorySlotGroup) this.player.getInventory();
        this.addMapping(SimpleContainerMapping.forPlayerInventory(inventorySlots));
        this.addMapping(new LimitedContainerMapping(ContainerSlotType.HOTBAR, inventorySlots, 9));
        this.addMapping(new LimitedContainerMapping(ContainerSlotType.HOTBAR_AND_INVENTORY, inventorySlots, 36));
        this.addMapping(new UIContainerMapping(ContainerSlotType.CURSOR, this.cursor));
        this.addMapping(new ContainerMapping(ContainerSlotType.CREATED_OUTPUT, new CloudCreatedOutputSlotGroup(this.player), 1, -CREATED_OUTPUT_PROTOCOL_SLOT));
    }
}
