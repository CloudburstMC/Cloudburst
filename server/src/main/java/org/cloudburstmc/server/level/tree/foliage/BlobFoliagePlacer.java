package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class BlobFoliagePlacer extends TreeFoliagePlacer {

    private final int height;

    public BlobFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, int height) {
        super(radius, offset);
        this.height = height;
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return this.height;
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        for (int y = offset; y >= offset - height; y--) {
            int currentRadius = Math.max(radius + attachment.radiusOffset() - 1 - y / 2, 0);
            this.row(context, attachment.position(), currentRadius, y, attachment.doubleTrunk());
        }
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return x == radius && z == radius && (random.nextInt(2) == 0 || y == 0);
    }
}
