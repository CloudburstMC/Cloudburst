package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class MegaJungleFoliagePlacer extends BlobFoliagePlacer {

    public MegaJungleFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, int height) {
        super(radius, offset, height);
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        int leafHeight = attachment.doubleTrunk() ? height : 1 + context.random().nextInt(2);
        for (int y = offset; y >= offset - leafHeight; y--) {
            this.row(context, attachment.position(), radius + attachment.radiusOffset() + 1 - y, y, attachment.doubleTrunk());
        }
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return x + z >= 7 || x * x + z * z > radius * radius;
    }
}
