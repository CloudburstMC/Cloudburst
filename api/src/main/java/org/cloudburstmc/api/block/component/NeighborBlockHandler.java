package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockType;

/**
 * Handles a change next to a block, such as a change of the signal it receives.
 */
@FunctionalInterface
public interface NeighborBlockHandler {

    /**
     * @param block         the block receiving the update
     * @param source        the type of the block that caused the update
     * @param movedByPiston whether a moving piston caused the update
     */
    void execute(Block block, BlockType source, boolean movedByPiston);
}
