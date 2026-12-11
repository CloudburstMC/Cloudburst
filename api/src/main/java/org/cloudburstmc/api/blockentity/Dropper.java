package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.inventory.slot.BlockDropperSlotGroup;

/**
 * A dropper block entity with a 9-slot inventory that ejects items into its level
 * or an adjacent container when powered by redstone.
 */
public interface Dropper extends BlockEntity, BlockDropperSlotGroup {
}
