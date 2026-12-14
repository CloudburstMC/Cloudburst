package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class MegaPineFoliagePlacer extends TreeFoliagePlacer {

    private final TreeIntProvider height;

    public MegaPineFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, TreeIntProvider height) {
        super(radius, offset);
        this.height = height;
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return this.height.sample(random);
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        Vector3i position = attachment.position();
        int previousRadius = 0;
        for (int y = position.getY() - height + offset; y <= position.getY() + offset; y++) {
            int relativeY = position.getY() - y;
            int smoothRadius = radius + attachment.radiusOffset() + (int) Math.floor((float) relativeY / height * 3.5f);
            int currentRadius = relativeY > 0 && smoothRadius == previousRadius && (y & 1) == 0 ? smoothRadius + 1 : smoothRadius;
            this.row(context, Vector3i.from(position.getX(), y, position.getZ()), currentRadius, 0, attachment.doubleTrunk());
            previousRadius = smoothRadius;
        }
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return x + z >= 7 || x * x + z * z > radius * radius;
    }
}
