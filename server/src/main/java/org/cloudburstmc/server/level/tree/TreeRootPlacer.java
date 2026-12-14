package org.cloudburstmc.server.level.tree;

import org.cloudburstmc.math.vector.Vector3i;

/**
 * Plans roots and determines where the trunk begins above them.
 */
public interface TreeRootPlacer {

    Vector3i trunkOrigin(TreePlacementContext context, Vector3i origin);

    boolean place(TreePlacementContext context, Vector3i origin, Vector3i trunkOrigin);
}
