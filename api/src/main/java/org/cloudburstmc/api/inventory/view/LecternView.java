package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.inventory.InventoryView;
import org.cloudburstmc.api.inventory.slot.BlockLecternSlotGroup;

/**
 * A view for reading the book on a lectern.
 */
public interface LecternView extends InventoryView {

    /**
     * Returns the lectern being read.
     */
    BlockLecternSlotGroup getLectern();

    /**
     * Returns the block being read from.
     */
    default Block getBlock() {
        return this.getLectern().getBlock();
    }
}
