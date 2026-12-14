package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class CherryFoliagePlacer extends TreeFoliagePlacer {

    private final TreeIntProvider height;
    private final float bottomHoleChance;
    private final float cornerHoleChance;
    private final float hangingChance;
    private final float hangingExtensionChance;

    public CherryFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, TreeIntProvider height, float bottomHoleChance, float cornerHoleChance, float hangingChance, float hangingExtensionChance) {
        super(radius, offset);
        this.height = height;
        this.bottomHoleChance = bottomHoleChance;
        this.cornerHoleChance = cornerHoleChance;
        this.hangingChance = hangingChance;
        this.hangingExtensionChance = hangingExtensionChance;
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return this.height.sample(random);
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        Vector3i origin = attachment.position().add(0, offset, 0);
        int currentRadius = radius + attachment.radiusOffset() - 1;
        this.row(context, origin, currentRadius - 2, height - 3, attachment.doubleTrunk());
        this.row(context, origin, currentRadius - 1, height - 4, attachment.doubleTrunk());

        for (int y = height - 5; y >= 0; y--) {
            this.row(context, origin, currentRadius, y, attachment.doubleTrunk());
        }

        this.hangingRow(context, origin, currentRadius, -1, attachment.doubleTrunk(), this.hangingChance, this.hangingExtensionChance);
        this.hangingRow(context, origin, currentRadius - 1, -2, attachment.doubleTrunk(), this.hangingChance, this.hangingExtensionChance);
    }

    @Override
    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        if (y == -1 && (x == radius || z == radius) && random.nextFloat() < this.bottomHoleChance) {
            return true;
        }

        boolean corner = x == radius && z == radius;
        return radius > 2 ? corner || x + z > radius * 2 - 2 && random.nextFloat() < this.cornerHoleChance : corner && random.nextFloat() < this.cornerHoleChance;
    }
}
