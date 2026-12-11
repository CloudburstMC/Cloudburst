package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Beacon;

/**
 * A {@link BeaconSlotGroup} backed by a real beacon block entity in the world.
 * Adds access to the backing {@link org.cloudburstmc.api.block.Block} and
 * {@link Beacon} block entity via {@link BlockSlotGroup}.
 *
 * @see BeaconSlotGroup
 * @see BlockSlotGroup
 */
public interface BlockBeaconSlotGroup extends BeaconSlotGroup, BlockSlotGroup<Beacon> {
}
