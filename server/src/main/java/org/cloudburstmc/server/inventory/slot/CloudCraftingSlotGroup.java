package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.CraftingSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * View-layer slot group for a crafting grid (2×2 = 4 slots).
 * Attached to a player; the crafting grid is always part of the player's UI.
 */
public class CloudCraftingSlotGroup extends CloudPlayerSlotGroup implements CraftingSlotGroup {

    public CloudCraftingSlotGroup(CloudPlayer holder) {
        super(SlotGroupTypes.CRAFTING, holder, new CloudInventory(4));
    }
}
