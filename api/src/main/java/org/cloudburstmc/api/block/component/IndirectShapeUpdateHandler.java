package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;

/**
 * Updates the shapes of blocks that a block reaches without touching them, after the block was
 * placed or removed, such as redstone wire one block above or below.
 */
@FunctionalInterface
public interface IndirectShapeUpdateHandler {

    /**
     * @param block the block in its old state when removed or its new state when placed
     * @param flags the {@link org.cloudburstmc.api.level.BlockUpdateFlags} of the shape updates
     * @param limit the remaining depth of recursive shape updates
     */
    void execute(Block block, int flags, int limit);
}
