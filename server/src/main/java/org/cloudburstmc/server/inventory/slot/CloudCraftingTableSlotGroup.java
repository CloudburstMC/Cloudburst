package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.CraftingTableSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * Server-side implementation of {@link CraftingTableSlotGroup} for the crafting table.
 * Wraps a 9-slot ephemeral storage representing the 3×3 crafting grid.
 * This is an ephemeral section with no block entity backing.
 */
public class CloudCraftingTableSlotGroup extends CloudSlotGroup implements CraftingTableSlotGroup {

    public CloudCraftingTableSlotGroup(CloudInventory inventoryStorage) {
        super(SlotGroupTypes.CRAFTING_TABLE, inventoryStorage);
    }
}
