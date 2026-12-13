package org.cloudburstmc.api.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockPlacementContext;
import org.cloudburstmc.api.block.BlockPlacementTarget;
import org.cloudburstmc.api.block.BlockState;

/**
 * Chooses a placement destination without changing the level.
 */
@FunctionalInterface
public interface PlacementTargetHandler {

    /**
     * Selects the block at which placement checks and state resolution will run.
     * The destination must be in the clicked block's level and within its build height.
     *
     * @param state    the state supplied by the held item
     * @param adjacent the block next to the clicked face
     * @param context  the original interaction
     * @return the destination, or {@code null} if no destination accepts the placement
     */
    @Nullable
    BlockPlacementTarget execute(BlockState state, Block adjacent, BlockPlacementContext context);
}
