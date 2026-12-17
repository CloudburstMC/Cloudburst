package org.cloudburstmc.api.level.chunk;

import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;

import java.util.function.Predicate;

/**
 * Reads the block states of one 16-by-16-by-16 chunk section. Blocks are changed through the owning {@link Chunk},
 * which keeps its height map and light up to date.
 *
 * <p>All coordinates are local to the section and range from {@code 0} to
 * {@code 15}, inclusive.
 */
public interface ChunkSection {

    /**
     * Returns the primary-layer block state at section-local coordinates.
     *
     * @param x the X coordinate
     * @param y the Y coordinate
     * @param z the Z coordinate
     * @return the block state
     */
    default BlockState getBlockState(int x, int y, int z) {
        return this.getBlockState(x, y, z, BlockLayer.PRIMARY);
    }

    /**
     * Returns the block state at section-local coordinates in the requested layer.
     *
     * @param x     the X coordinate from {@code 0} to {@code 15}
     * @param y     the Y coordinate from {@code 0} to {@code 15}
     * @param z     the Z coordinate from {@code 0} to {@code 15}
     * @param layer the block layer
     * @return the block state
     */
    BlockState getBlockState(int x, int y, int z, BlockLayer layer);

    /**
     * Returns whether a block in either layer may match. False means none does. True can also come from a state that
     * was here earlier and has since been replaced, so check the blocks themselves when that matters.
     *
     * @param predicate the test for each block state
     * @return false if no block in this section matches
     */
    boolean maybeHas(Predicate<BlockState> predicate);
}
