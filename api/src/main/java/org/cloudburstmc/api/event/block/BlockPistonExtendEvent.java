package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.util.Direction;

import java.util.List;

/**
 * Called when a piston is about to extend.
 */
public class BlockPistonExtendEvent extends BlockPistonEvent {

    private final List<Block> blocks;

    public BlockPistonExtendEvent(Block block, List<Block> blocks, Direction direction, boolean sticky) {
        super(block, direction, sticky);
        this.blocks = List.copyOf(blocks);
    }

    /**
     * Gets the blocks the piston moves or breaks, the moved blocks first.
     *
     * @return an unmodifiable list of the blocks
     */
    public List<Block> getBlocks() {
        return this.blocks;
    }
}
