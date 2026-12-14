package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class AcaciaFoliagePlacer extends TreeFoliagePlacer {

    public AcaciaFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset) {
        super(radius, offset);
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return 0;
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        Vector3i position = attachment.position().add(0, offset, 0);
        this.row(context, position, radius + attachment.radiusOffset(), -1 - height, attachment.doubleTrunk());
        this.row(context, position, radius - 1, -height, attachment.doubleTrunk());
        this.row(context, position, radius + attachment.radiusOffset() - 1, 0, attachment.doubleTrunk());
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return y == 0 ? (x > 1 || z > 1) && x != 0 && z != 0 : x == radius && z == radius && radius > 0;
    }
}
