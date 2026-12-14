package org.cloudburstmc.api.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.TreeGrowthResult;

import java.util.random.RandomGenerator;

/**
 * Selects and plans trees grown from a block without changing the level.
 */
public interface TreeGrower {

    /**
     * Checks whether growth can be attempted, including any required sapling arrangement.
     * This does not guarantee enough space for the selected tree.
     *
     * @param block the growth origin
     * @return whether a growth attempt is supported
     */
    boolean canGrow(Block block);

    /**
     * Proposes a tree without changing blocks or firing growth events.
     *
     * @param block  the growth origin
     * @param random the randomness used to select and shape the tree
     * @return the proposed tree, or {@code null} if this growth attempt fails
     */
    @Nullable
    TreeGrowthResult grow(Block block, RandomGenerator random);
}
