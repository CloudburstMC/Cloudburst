package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class FancyFoliagePlacer extends BlobFoliagePlacer {

    public FancyFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, int height) {
        super(radius, offset, height);
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        for (int y = offset; y >= offset - height; y--) {
            int currentRadius = radius + (y != offset && y != offset - height ? 1 : 0);
            this.row(context, attachment.position(), currentRadius, y, attachment.doubleTrunk());
        }
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return (x + 0.5f) * (x + 0.5f) + (z + 0.5f) * (z + 0.5f) > radius * radius;
    }
}
