package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.util.Direction;

import java.util.List;

/**
 * Called when a piston is about to retract.
 */
public class BlockPistonRetractEvent extends BlockPistonEvent {

    private final List<Block> blocks;

    public BlockPistonRetractEvent(Block block, List<Block> blocks, Direction direction, boolean sticky) {
        super(block, direction, sticky);
        this.blocks = List.copyOf(blocks);
    }

    /**
     * Gets the blocks the piston pulls or breaks, the pulled blocks first. The list is empty when
     * the piston pulls nothing.
     *
     * @return an unmodifiable list of the blocks
     */
    public List<Block> getBlocks() {
        return this.blocks;
    }
}
