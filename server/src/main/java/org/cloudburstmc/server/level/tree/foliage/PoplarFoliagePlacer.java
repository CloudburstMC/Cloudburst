package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class PoplarFoliagePlacer extends TreeFoliagePlacer {

    private final TreeIntProvider height;
    private final float sideHoleChance;

    public PoplarFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, TreeIntProvider height, float sideHoleChance) {
        super(radius, offset);
        this.height = height;
        this.sideHoleChance = sideHoleChance;
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return this.height.sample(random);
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        Vector3i origin = attachment.position().add(0, offset, 0);
        int currentRadius = radius + attachment.radiusOffset() - 1;
        boolean flip = context.random().nextBoolean();
        this.rhombusRow(context, origin, currentRadius - 2, height - 1, attachment.doubleTrunk(), height, flip);
        this.rhombusRow(context, origin, currentRadius - 1, height - 2, attachment.doubleTrunk(), height, flip);
        this.rhombusRow(context, origin, currentRadius - 1, height - 3, attachment.doubleTrunk(), height, flip);

        for (int y = height - 4; y >= 1; y--) {
            this.rhombusRow(context, origin, currentRadius, y, attachment.doubleTrunk(), height, flip);
        }

        this.addBranches(context, origin, currentRadius, height - 4, attachment.doubleTrunk(), height, flip);
        this.rhombusRow(context, origin, currentRadius - 1, 0, attachment.doubleTrunk(), height, flip);
        this.rhombusRow(context, origin, Math.clamp(currentRadius - 2, 1, 2), -1, attachment.doubleTrunk(), height, flip);
    }

    private void rhombusRow(TreePlacementContext context, Vector3i origin, int radius, int y, boolean doubled, int height, boolean flip) {
        for (int x = -radius; x <= radius + (doubled ? 1 : 0); x++) {
            for (int z = -radius; z <= radius + (doubled ? 1 : 0); z++) {
                boolean partial = y == height - 1 || y == height - 2;
                if (partial && (Math.abs(x) == radius || Math.abs(z) == radius)) {
                    continue;
                }

                int sideRemoval = context.random().nextFloat() <= this.sideHoleChance ? 1 : 0;
                if (within(radius, x, z, cornerCut(x, z, radius, partial, flip), sideRemoval)) {
                    context.placeLeaf(origin.add(x, y, z));
                }
            }
        }
    }

    private void addBranches(TreePlacementContext context, Vector3i origin, int radius, int y, boolean doubled, int height, boolean flip) {
        for (int x = -radius; x <= radius + (doubled ? 1 : 0); x++) {
            for (int z = -radius; z <= radius + (doubled ? 1 : 0); z++) {
                int dx = Math.abs(x);
                int dz = Math.abs(z);
                boolean partial = y == height - 1 || y == height - 2;
                if (within(radius, x, z, cornerCut(x, z, radius, partial, flip), 2) && (dz == 0 && radius - dx >= 4 || dx == 0 && radius - dz >= 4)) {
                    context.replaceLeafWithLog(origin.add(x, y, z), dz == 0 ? Direction.Axis.X : Direction.Axis.Z);
                }
            }
        }
    }

    private static int cornerCut(int x, int z, int radius, boolean partial, boolean flip) {
        boolean smallCorner = flip ? x > 0 && z > 0 || x < 0 && z < 0 : x > 0 && z < 0 || x < 0 && z > 0;
        return smallCorner ? radius - 1 : partial ? radius + 1 : radius;
    }

    private static boolean within(int radius, int x, int z, int cornerCut, int sideRemoval) {
        return Math.abs(x) + Math.abs(z) <= radius * 2 - cornerCut - sideRemoval;
    }
}
