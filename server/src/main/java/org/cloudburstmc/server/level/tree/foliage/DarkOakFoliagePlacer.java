package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class DarkOakFoliagePlacer extends TreeFoliagePlacer {

    public DarkOakFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset) {
        super(radius, offset);
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return 4;
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        Vector3i position = attachment.position().add(0, offset, 0);
        boolean doubled = attachment.doubleTrunk();
        if (doubled) {
            this.row(context, position, radius + 2, -1, true);
            this.row(context, position, radius + 3, 0, true);
            this.row(context, position, radius + 2, 1, true);
            if (context.random().nextBoolean()) {
                this.row(context, position, radius, 2, true);
            }
        } else {
            this.row(context, position, radius + 2, -1, false);
            this.row(context, position, radius + 1, 0, false);
        }
    }

    @Override
    protected boolean isExcludedPosition(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        if (y == 0 && doubleTrunk && (x == -radius || x >= radius) && (z == -radius || z >= radius)) {
            return true;
        }

        return super.isExcludedPosition(random, x, y, z, radius, doubleTrunk);
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        if (y == -1 && !doubleTrunk) {
            return x == radius && z == radius;
        }

        return y == 1 && x + z > radius * 2 - 2;
    }
}
