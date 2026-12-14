package org.cloudburstmc.server.level.tree.trunk;

import lombok.NoArgsConstructor;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

@NoArgsConstructor
public class FancyTrunkPlacer implements TreeTrunkPlacer {

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int treeHeight) {
        RandomGenerator random = context.random();
        int height = treeHeight + 2;
        int trunkHeight = (int) Math.floor(height * 0.618);
        int trunkTop = origin.getY() + trunkHeight;
        context.soil(origin.sub(0, 1, 0));
        List<FoliageBranch> branches = new ArrayList<>();
        branches.add(new FoliageBranch(origin.add(0, height - 5, 0), trunkTop));

        for (int y = height - 5; y >= 0; y--) {
            float shape = shape(height, y);
            if (shape < 0) {
                continue;
            }

            double radius = shape * (random.nextFloat() + 0.328);
            double angle = random.nextFloat() * 2.0f * Math.PI;
            int x = (int) Math.floor(radius * Math.sin(angle) + 0.5);
            int z = (int) Math.floor(radius * Math.cos(angle) + 0.5);
            Vector3i start = origin.add(x, y - 1, z);
            if (!limb(context, start, start.add(0, 5, 0), false)) {
                continue;
            }

            double branchHeight = start.getY() - Math.sqrt(x * x + z * z) * 0.381;
            int baseY = branchHeight > trunkTop ? trunkTop : (int) branchHeight;
            Vector3i base = Vector3i.from(origin.getX(), baseY, origin.getZ());
            if (limb(context, base, start, false)) {
                branches.add(new FoliageBranch(start, baseY));
            }
        }

        limb(context, origin, origin.add(0, trunkHeight, 0), true);
        List<FoliageAttachment> attachments = new ArrayList<>();
        for (FoliageBranch branch : branches) {
            if (branch.baseY() - origin.getY() < height * 0.2) {
                continue;
            }

            Vector3i base = Vector3i.from(origin.getX(), branch.baseY(), origin.getZ());
            if (!base.equals(branch.position())) {
                limb(context, base, branch.position(), true);
            }

            attachments.add(new FoliageAttachment(branch.position(), 0, false));
        }

        return attachments;
    }

    private static boolean limb(TreePlacementContext context, Vector3i start, Vector3i end, boolean place) {
        Vector3i delta = end.sub(start);
        int steps = Math.max(Math.abs(delta.getX()), Math.max(Math.abs(delta.getY()), Math.abs(delta.getZ())));
        if (steps == 0) {
            if (place) {
                context.placeLog(start);
            }

            return true;
        }

        float dx = (float) delta.getX() / steps;
        float dy = (float) delta.getY() / steps;
        float dz = (float) delta.getZ() / steps;
        for (int i = 0; i <= steps; i++) {
            Vector3i position = start.add((int) Math.floor(0.5f + i * dx), (int) Math.floor(0.5f + i * dy), (int) Math.floor(0.5f + i * dz));
            if (place) {
                int x = Math.abs(position.getX() - start.getX());
                int z = Math.abs(position.getZ() - start.getZ());
                Direction.Axis axis = Math.max(x, z) == 0 ? Direction.Axis.Y : x >= z ? Direction.Axis.X : Direction.Axis.Z;
                context.placeLog(position, axis);
            } else if (!context.free(position)) {
                return false;
            }
        }

        return true;
    }

    private static float shape(int height, int y) {
        if (y < height * 0.3f) {
            return -1;
        }

        float radius = height / 2.0f;
        float adjacent = radius - y;
        if (Math.abs(adjacent) >= radius) {
            return 0;
        }

        return (float) Math.sqrt(radius * radius - adjacent * adjacent) * 0.5f;
    }

    private record FoliageBranch(Vector3i position, int baseY) {
    }
}
