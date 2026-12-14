package org.cloudburstmc.api.block;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityState;

import java.util.Objects;

/**
 * An editable proposed block and its captured block entity contents.
 * Editing this object does not change the level.
 */
public class BlockCapture {

    private final Block block;
    private BlockState state;
    private @Nullable BlockEntityState blockEntity;

    /**
     * Creates a state-only proposal without reading the level or capturing block entity contents.
     *
     * @param block the original block
     * @param state the proposed state
     */
    public BlockCapture(Block block, BlockState state) {
        this.block = Objects.requireNonNull(block, "block");
        this.state = Objects.requireNonNull(state, "state");
    }

    /**
     * Creates a proposal with independent copies of supplied contents.
     *
     * @param block    the original block
     * @param state    the proposed state
     * @param contents captured contents for the proposed block
     * @throws IllegalArgumentException if the contents do not match the proposed block
     */
    public BlockCapture(Block block, BlockState state, BlockEntitySnapshot contents) {
        this.block = Objects.requireNonNull(block, "block");
        this.state = Objects.requireNonNull(state, "state");

        this.setBlockEntityState(Objects.requireNonNull(contents, "contents").createState());
    }

    /**
     * @return the original block and states used to validate this proposal
     */
    public Block getBlock() {
        return this.block;
    }

    /**
     * @return the proposed block state
     */
    public BlockState getState() {
        return this.state;
    }

    /**
     * Replaces the proposed state, retaining compatible captured contents and discarding incompatible contents.
     * Does not create default block entity contents.
     *
     * @param state the new proposed state
     */
    public void setState(BlockState state) {
        this.state = Objects.requireNonNull(state, "state");

        if (this.blockEntity != null
                && !this.block.getLevel().getServer().getBlockEntityRegistry().isValid(this.blockEntity.getType(), state)) {
            this.blockEntity = null;
        }
    }

    /**
     * @return editable captured contents, or null if no block entity is proposed
     */
    public @Nullable BlockEntityState getBlockEntityState() {
        return this.blockEntity;
    }

    /**
     * Replaces the captured contents without changing the level.
     *
     * @param contents the replacement capture, or null to apply only the block state
     * @throws IllegalArgumentException if the contents do not match the proposed block
     */
    public void setBlockEntityState(@Nullable BlockEntityState contents) {
        if (contents != null && !this.block.getLevel().getServer().getBlockEntityRegistry().isValid(contents.getType(), this.state)) {
            throw new IllegalArgumentException("Captured contents do not match the proposed block");
        }

        this.blockEntity = contents;
    }
}
