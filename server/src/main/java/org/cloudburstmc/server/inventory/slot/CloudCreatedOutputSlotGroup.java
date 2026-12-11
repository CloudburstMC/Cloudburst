package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.CreatedOutputSlotGroup;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.inventory.ServerSlotGroupTypes;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Slot group implementation for the ephemeral single-slot crafting output. Held by a player
 * and represents the item produced by the current crafting recipe before it is taken.
 */
public class CloudCreatedOutputSlotGroup extends CloudSlotGroup implements CreatedOutputSlotGroup {

    private final CloudPlayer player;

    public CloudCreatedOutputSlotGroup(CloudPlayer player) {
        super(ServerSlotGroupTypes.CREATED_OUTPUT, new CloudInventory(1));
        this.player = player;
    }

    @Override
    public Player getHolder() {
        return this.player;
    }
}
