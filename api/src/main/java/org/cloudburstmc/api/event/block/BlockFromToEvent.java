package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;

import static java.util.Objects.requireNonNull;

/**
 * Called before liquid spreads or a dragon egg teleports to another block.
 * Cancelling keeps the destination unchanged by that movement.
 */
public class BlockFromToEvent extends CancellableBlockEvent {

    private final Block toBlock;

    /**
     * @param source  the source block
     * @param toBlock the destination block
     */
    public BlockFromToEvent(Block source, Block toBlock) {
        super(requireNonNull(source, "source"));
        this.toBlock = requireNonNull(toBlock, "toBlock");
    }

    /**
     * Returns the destination block.
     */
    public Block getToBlock() {
        return this.toBlock;
    }
}
