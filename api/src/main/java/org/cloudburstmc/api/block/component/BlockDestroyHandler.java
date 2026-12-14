package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockLootContext;

/**
 * Removes a block and applies any multi-block or neighbor effects of destruction.
 * Loot is resolved separately.
 */
@FunctionalInterface
public interface BlockDestroyHandler {

    /**
     * @param block   the block being destroyed
     * @param context the tool, responsible entity and random source for the break
     */
    void execute(Block block, BlockLootContext context);
}
