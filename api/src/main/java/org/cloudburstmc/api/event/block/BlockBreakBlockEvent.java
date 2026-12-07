package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.item.ItemStack;

import java.util.List;

/**
 * Called when a block breaks another block and the broken block drops its items, such as a
 * piston pushing into it or liquid flowing over it.
 */
public class BlockBreakBlockEvent extends BlockExpEvent {

    private final Block source;
    private final List<ItemStack> drops;

    public BlockBreakBlockEvent(Block block, Block source, List<ItemStack> drops) {
        super(block, 0);
        this.source = source;
        this.drops = drops;
    }

    /**
     * Gets the items the broken block drops. Listeners can change the list.
     *
     * @return the drops
     */
    public List<ItemStack> getDrops() {
        return this.drops;
    }

    /**
     * Gets the block that broke the block.
     *
     * @return the source block
     */
    public Block getSource() {
        return this.source;
    }
}
