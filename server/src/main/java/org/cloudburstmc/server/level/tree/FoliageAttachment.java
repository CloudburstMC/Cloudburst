package org.cloudburstmc.server.level.tree;

import org.cloudburstmc.math.vector.Vector3i;

/**
 * A crown origin produced by trunk placement.
 *
 * @param position     foliage origin in level coordinates
 * @param radiusOffset adjustment to the configured foliage radius
 * @param doubleTrunk  whether the crown spans a two-by-two trunk
 */
public record FoliageAttachment(Vector3i position, int radiusOffset, boolean doubleTrunk) {
}
