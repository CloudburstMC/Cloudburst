package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.HotbarSlotGroup;
import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;
import org.cloudburstmc.api.inventory.view.HudView;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.mapping.LimitedContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudHotbarSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * The always-present HUD view shown to the player. Exposes hotbar and offhand slot mappings
 * and acts as the base layer of the player's view stack.
 */
public class CloudHudView extends CloudInventoryView implements HudView {

    private final CloudHotbarSlotGroup hotbar;

    public CloudHudView(CloudPlayer player) {
        super(InventoryTypes.HUD, player);
        this.hotbar = new CloudHotbarSlotGroup(player);
    }

    @Override
    protected void setupMappings() {
        this.addMapping(new LimitedContainerMapping(ContainerSlotType.HOTBAR, this.hotbar, 9));
        this.addMapping(new LimitedContainerMapping(ContainerSlotType.HOTBAR_AND_INVENTORY, this.hotbar, 9));
        this.addMapping(ContainerMapping.forOffhand(this.player.getOffhand()));
    }

    @Override
    public HotbarSlotGroup getHotbar() {
        return this.hotbar;
    }

    @Override
    public OffhandSlotGroup getOffhand() {
        return this.player.getOffhand();
    }
}
