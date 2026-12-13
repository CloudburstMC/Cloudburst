package org.cloudburstmc.api.block;

import org.cloudburstmc.api.util.Direction;

import java.util.Objects;

/**
 * The selected destination for a block placement.
 *
 * @param block         the block to replace
 * @param placementFace the face used to resolve the placed state's orientation
 */
public record BlockPlacementTarget(Block block, Direction placementFace) {

    /**
     * @throws NullPointerException if the block or placement face is null
     */
    public BlockPlacementTarget {
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(placementFace, "placementFace");
    }
}
