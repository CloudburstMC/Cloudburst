package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.util.Direction;

/**
 * Reacts to a neighbor whose state changed by returning the state this block should have.
 * Returning air removes the block and drops its loot.
 */
@FunctionalInterface
public interface ShapeUpdateHandler {

    /**
     * @param block     the block being updated
     * @param direction the direction from this block toward the neighbor
     * @param neighbor  the neighbor in its new state
     * @return the new state of this block, or its current state to keep it
     */
    BlockState execute(Block block, Direction direction, Block neighbor);
}
