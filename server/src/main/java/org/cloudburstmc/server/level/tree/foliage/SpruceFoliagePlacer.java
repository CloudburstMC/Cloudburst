package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class SpruceFoliagePlacer extends TreeFoliagePlacer {

    private final TreeIntProvider trunkHeight;

    public SpruceFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, TreeIntProvider trunkHeight) {
        super(radius, offset);
        this.trunkHeight = trunkHeight;
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return Math.max(4, treeHeight - this.trunkHeight.sample(random));
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        int currentRadius = context.random().nextInt(2);
        int maximumRadius = 1;
        int minimumRadius = 0;
        for (int y = offset; y >= -height; y--) {
            this.row(context, attachment.position(), currentRadius, y, attachment.doubleTrunk());
            if (currentRadius >= maximumRadius) {
                currentRadius = minimumRadius;
                minimumRadius = 1;
                maximumRadius = Math.min(maximumRadius + 1, radius + attachment.radiusOffset());
            } else {
                currentRadius++;
            }
        }
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return x == radius && z == radius && radius > 0;
    }
}
