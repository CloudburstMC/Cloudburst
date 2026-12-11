package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Crafter;

/**
 * A {@link CrafterSlotGroup} backed by a real crafter block entity in the world.
 * Adds access to the backing {@link org.cloudburstmc.api.block.Block} and
 * {@link Crafter} block entity via {@link BlockSlotGroup}.
 *
 * @see CrafterSlotGroup
 * @see BlockSlotGroup
 */
public interface BlockCrafterSlotGroup extends CrafterSlotGroup, BlockSlotGroup<Crafter> {
}
