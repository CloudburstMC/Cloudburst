package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Furnace;

/**
 * Furnace slots with access to the backing block and block entity.
 */
public interface BlockFurnaceSlotGroup extends FurnaceSlotGroup, BlockSlotGroup<Furnace> {
}
