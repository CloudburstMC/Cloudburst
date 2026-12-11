package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.BrewingStand;

/**
 * A {@link BrewingStandSlotGroup} backed by a real brewing stand block entity in the world.
 * Adds access to the backing {@link org.cloudburstmc.api.block.Block} and
 * {@link BrewingStand} block entity via {@link BlockSlotGroup}.
 *
 * @see BrewingStandSlotGroup
 * @see BlockSlotGroup
 */
public interface BlockBrewingStandSlotGroup extends BrewingStandSlotGroup, BlockSlotGroup<BrewingStand> {
}
