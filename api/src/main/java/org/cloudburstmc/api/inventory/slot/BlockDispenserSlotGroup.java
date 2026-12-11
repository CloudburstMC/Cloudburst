package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Dispenser;

/**
 * A {@link DispenserSlotGroup} backed by a real dispenser block entity in the world.
 *
 * <p>Combines the 9-slot dispenser grid contract with {@link BlockSlotGroup} to expose
 * {@link BlockSlotGroup#getBlock()} and {@link BlockSlotGroup#getBlockEntity()}.</p>
 *
 * @see DispenserSlotGroup
 * @see org.cloudburstmc.api.blockentity.Dispenser
 */
public interface BlockDispenserSlotGroup extends DispenserSlotGroup, BlockSlotGroup<Dispenser> {
}
