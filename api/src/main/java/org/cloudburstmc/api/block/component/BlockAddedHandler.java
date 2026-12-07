package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;

/**
 * Runs after a state is stored at a position.
 */
@FunctionalInterface
public interface BlockAddedHandler {

    /**
     * @param block         the block in its new state
     * @param oldState      the state that was replaced
     * @param movedByPiston whether a moving piston stored the state
     */
    void execute(Block block, BlockState oldState, boolean movedByPiston);
}
