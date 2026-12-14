package org.cloudburstmc.server.level.tree;

import org.cloudburstmc.math.vector.Vector3i;

import java.util.List;

/**
 * Plans a trunk and returns the origins used to place its foliage.
 */
@FunctionalInterface
public interface TreeTrunkPlacer {

    List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height);
}
