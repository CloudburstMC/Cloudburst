package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Dropper;

/**
 * A {@link DropperSlotGroup} backed by a real dropper block entity in the world.
 *
 * <p>Combines the 3×3 dropper storage contract with {@link BlockSlotGroup} to expose
 * {@link BlockSlotGroup#getBlock()} and {@link BlockSlotGroup#getBlockEntity()}.</p>
 *
 * @see DropperSlotGroup
 * @see org.cloudburstmc.api.blockentity.Dropper
 */
public interface BlockDropperSlotGroup extends DropperSlotGroup, BlockSlotGroup<Dropper> {
}
