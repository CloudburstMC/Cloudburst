package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.block.Block;

/**
 * A read-only view of the slot involved in an automated composter transfer.
 */
public interface ComposterSlotGroup extends SlotGroup {

    /**
     * Returns the composter involved in the transfer.
     */
    Block getBlock();
}
