package org.cloudburstmc.api.event.block;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockCapture;
import org.cloudburstmc.api.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Fired before changes caused by fertilizing a block are applied.
 * Cancellation prevents the proposed changes, item drops and fertilizer consumption.
 */
public class BlockFertilizeEvent extends CancellableBlockEvent {

    private final @Nullable Player player;
    private final List<BlockCapture> blocks;

    /**
     * Creates a fertilization event.
     *
     * @param block  the block being fertilized
     * @param player the player that caused the fertilization, or {@code null}
     * @param blocks the proposed block changes
     */
    public BlockFertilizeEvent(Block block, @Nullable Player player, List<BlockCapture> blocks) {
        super(block);
        this.player = player;
        this.blocks = new ArrayList<>(Objects.requireNonNull(blocks, "blocks"));
    }

    /**
     * Gets the player that caused the fertilization.
     *
     * @return the player, or {@code null} for a non-player cause
     */
    public @Nullable Player getPlayer() {
        return this.player;
    }

    /**
     * Gets the mutable list of proposed block changes.
     * Each capture's state and block entity contents can also be edited directly.
     * Changes are applied in list order after listeners return. Removing an entry prevents
     * that change but does not prevent fertilizer consumption.
     * Entries may be added or replaced. All entries must belong to the fertilized block's level.
     * Any block entity contents must match the proposed block type.
     * Fertilization is abandoned if the source or a listed block changes before application.
     *
     * @return the proposed block changes
     */
    public List<BlockCapture> getBlocks() {
        return this.blocks;
    }
}
