package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;

/**
 * Runs after a block was replaced by a block of another type.
 */
@FunctionalInterface
public interface BlockRemovedHandler {

    /**
     * @param block         the removed block, in its old state
     * @param movedByPiston whether a moving piston removed the block
     */
    void execute(Block block, boolean movedByPiston);
}
