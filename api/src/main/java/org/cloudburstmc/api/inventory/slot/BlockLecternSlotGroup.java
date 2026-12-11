package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.Lectern;

/**
 * Lectern slots with access to the backing block and lectern state.
 */
public interface BlockLecternSlotGroup extends LecternSlotGroup, BlockSlotGroup<Lectern> {
}
