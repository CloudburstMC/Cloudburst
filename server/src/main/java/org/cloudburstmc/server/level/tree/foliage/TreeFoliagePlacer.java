package org.cloudburstmc.server.level.tree.foliage;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class TreeFoliagePlacer {

    private final TreeIntProvider radius;
    private final TreeIntProvider offset;

    public abstract int height(RandomGenerator random, int treeHeight);

    public int radius(RandomGenerator random) {
        return this.radius.sample(random);
    }

    public void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius) {
        this.place(context, treeHeight, attachment, height, radius, this.offset.sample(context.random()));
    }

    protected abstract void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset);

    protected boolean skip(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        return false;
    }

    protected boolean isExcludedPosition(RandomGenerator random, int x, int y, int z, int radius, boolean doubleTrunk) {
        int dx = doubleTrunk ? Math.min(Math.abs(x), Math.abs(x - 1)) : Math.abs(x);
        int dz = doubleTrunk ? Math.min(Math.abs(z), Math.abs(z - 1)) : Math.abs(z);
        return this.skip(random, dx, y, dz, radius, doubleTrunk);
    }

    protected void row(TreePlacementContext context, Vector3i origin, int radius, int y, boolean doubleTrunk) {
        int extension = doubleTrunk ? 1 : 0;
        for (int x = -radius; x <= radius + extension; x++) {
            for (int z = -radius; z <= radius + extension; z++) {
                if (this.isExcludedPosition(context.random(), x, y, z, radius, doubleTrunk)) {
                    continue;
                }

                context.placeLeaf(origin.add(x, y, z));
            }
        }
    }

    protected void hangingRow(TreePlacementContext context, Vector3i origin, int radius, int y, boolean doubleTrunk, float chance, float extensionChance) {
        this.row(context, origin, radius, y, doubleTrunk);
        int extension = doubleTrunk ? 1 : 0;
        Vector3i logPosition = origin.sub(0, 1, 0);
        for (Direction along : Direction.Plane.HORIZONTAL) {
            Direction outward = along.rotateClockwise();
            int edgeDistance = radius + (outward.getStepX() + outward.getStepZ() > 0 ? extension : 0);
            Vector3i position = along.relative(outward.relative(origin.add(0, y - 1, 0), edgeDistance), -radius);
            for (int step = -radius; step < radius + extension; step++) {
                if (context.hasFoliage(position.add(0, 1, 0)) && extension(context, position, logPosition, chance)) {
                    extension(context, position.sub(0, 1, 0), logPosition, extensionChance);
                }

                position = along.relative(position);
            }
        }
    }

    private static boolean extension(TreePlacementContext context, Vector3i position, Vector3i origin, float chance) {
        int distance = Math.abs(position.getX() - origin.getX()) + Math.abs(position.getY() - origin.getY()) + Math.abs(position.getZ() - origin.getZ());
        return distance < 7 && context.random().nextFloat() <= chance && context.placeLeaf(position);
    }
}
