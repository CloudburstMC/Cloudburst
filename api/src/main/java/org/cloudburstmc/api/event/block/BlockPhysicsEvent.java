package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;

import java.util.Objects;

/**
 * Called before a block reacts to a change in a neighboring block, and before a changed block
 * updates the shapes of its neighbors.
 *
 * <p>This is a high-frequency event. Cancelling it can leave blocks in states
 * that their normal survival rules do not permit.</p>
 */
public class BlockPhysicsEvent extends CancellableBlockEvent {

    private final BlockState changed;
    private final Block sourceBlock;

    /**
     * Creates a block physics event for a block that caused the update itself.
     *
     * @param block   the block receiving the physics update
     * @param changed the state of that block when the update began
     */
    public BlockPhysicsEvent(Block block, BlockState changed) {
        this(block, changed, block);
    }

    /**
     * Creates a block physics event.
     *
     * @param block       the block receiving the physics update
     * @param changed     the state of that block when the update began
     * @param sourceBlock the block that caused the update
     */
    public BlockPhysicsEvent(Block block, BlockState changed, Block sourceBlock) {
        super(block);
        this.changed = Objects.requireNonNull(changed, "changed");
        this.sourceBlock = Objects.requireNonNull(sourceBlock, "sourceBlock");
    }

    /**
     * Gets the block that caused the update. This is the updated block itself when no other
     * block caused it.
     *
     * @return the source block
     */
    public Block getSourceBlock() {
        return this.sourceBlock;
    }

    /**
     * Gets the type of the block receiving the update.
     *
     * @return the changed block type
     */
    public BlockType getChangedType() {
        return this.changed.getType();
    }

    /**
     * Gets the state of the block receiving the update.
     *
     * @return the changed block state
     */
    public BlockState getChangedState() {
        return this.changed;
    }
}
