package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.util.Direction;

/**
 * Called when a piston is about to extend or retract.
 */
public abstract class BlockPistonEvent extends CancellableBlockEvent {

    private final Direction direction;
    private final boolean sticky;

    protected BlockPistonEvent(Block block, Direction direction, boolean sticky) {
        super(block);
        this.direction = direction;
        this.sticky = sticky;
    }

    /**
     * Gets whether the piston pulls blocks back when it retracts.
     *
     * @return whether the piston is sticky
     */
    public boolean isSticky() {
        return this.sticky;
    }

    /**
     * Gets the direction the piston moves blocks in, or the piston facing direction
     * when it retracts without pulling any blocks.
     *
     * @return the direction of the move
     */
    public Direction getDirection() {
        return this.direction;
    }
}
