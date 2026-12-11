package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.EnderChestSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Slot group implementation for a player's personal 27-slot ender chest, delegating to the
 * player's own persistent ender chest storage.
 */
public class CloudEnderChestSlotGroup extends CloudPlayerSlotGroup implements EnderChestSlotGroup {

    public CloudEnderChestSlotGroup(CloudPlayer holder) {
        super(SlotGroupTypes.ENDER_CHEST, holder, holder.getEnderChestStorage());
    }
}
