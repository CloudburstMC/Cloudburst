package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;

import java.util.Objects;

/**
 * Fired before farmland dries out or is hydrated by water or rain.
 * Cancellation keeps the current moisture.
 */
public class MoistureChangeEvent extends CancellableBlockEvent {

    private BlockState newState;

    /**
     * Creates a moisture change event.
     *
     * @param block    the block whose moisture will change
     * @param newState the proposed state
     */
    public MoistureChangeEvent(Block block, BlockState newState) {
        super(block);
        this.newState = Objects.requireNonNull(newState, "newState");
    }

    /**
     * Gets the proposed state.
     *
     * @return the proposed state
     */
    public BlockState getNewState() {
        return this.newState;
    }

    /**
     * Sets the state to apply unless the event is canceled.
     *
     * @param newState the replacement state
     */
    public void setNewState(BlockState newState) {
        this.newState = Objects.requireNonNull(newState, "newState");
    }
}
