package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.inventory.slot.BlockLecternSlotGroup;

/**
 * A lectern block entity that holds a book and tracks the currently displayed page.
 */
public interface Lectern extends BlockEntity, BlockLecternSlotGroup {
}
