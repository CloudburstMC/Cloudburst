package org.cloudburstmc.api.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * Handles placement of a block state in a level.
 */
@FunctionalInterface
public interface PlaceBlockHandler {

    /**
     * Places the state at the selected block.
     *
     * @param blockState    the block state being placed
     * @param block         the block being replaced, which gives the level and the position
     * @param player        the player placing the block, or {@code null} when a block places it
     * @param face          the clicked face
     * @param clickPosition the click position within the block
     * @return whether placement succeeded
     */
    boolean execute(BlockState blockState, Block block, @Nullable Player player, Direction face, Vector3f clickPosition);
}
