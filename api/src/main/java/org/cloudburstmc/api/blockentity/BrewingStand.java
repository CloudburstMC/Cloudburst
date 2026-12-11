package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.inventory.slot.BlockBrewingStandSlotGroup;

/**
 * A brewing stand block entity that brews potions from an ingredient and up to three bottles.
 */
public interface BrewingStand extends BlockEntity, BlockBrewingStandSlotGroup {
}
