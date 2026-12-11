package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Hopper;

/**
 * A {@link HopperSlotGroup} backed by a real hopper block entity in the world.
 *
 * <p>Combines the 5-slot hopper storage contract with {@link BlockSlotGroup} to expose
 * {@link BlockSlotGroup#getBlock()} and {@link BlockSlotGroup#getBlockEntity()}.</p>
 *
 * @see HopperSlotGroup
 * @see org.cloudburstmc.api.blockentity.Hopper
 */
public interface BlockHopperSlotGroup extends HopperSlotGroup, BlockSlotGroup<Hopper> {
}
