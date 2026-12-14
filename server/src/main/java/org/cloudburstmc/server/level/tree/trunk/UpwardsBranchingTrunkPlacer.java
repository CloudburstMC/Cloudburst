package org.cloudburstmc.server.level.tree.trunk;

import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class UpwardsBranchingTrunkPlacer implements TreeTrunkPlacer {

    private final TreeIntProvider extraBranchSteps;
    private final float branchChance;
    private final TreeIntProvider extraBranchLength;

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        List<FoliageAttachment> attachments = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            Vector3i log = origin.add(0, y, 0);
            if (context.placeLog(log) && y < height - 1 && context.random().nextFloat() < this.branchChance) {
                Direction direction = Direction.Plane.HORIZONTAL.random(context.random());
                int length = this.extraBranchLength.sample(context.random());
                int start = Math.max(0, length - this.extraBranchLength.sample(context.random()) - 1);
                this.branch(context, attachments, log, direction, start, this.extraBranchSteps.sample(context.random()), height);
            }

            if (y == height - 1) {
                attachments.add(new FoliageAttachment(log.add(0, 1, 0), 0, false));
            }
        }

        return attachments;
    }

    private void branch(TreePlacementContext context, List<FoliageAttachment> attachments, Vector3i origin, Direction direction, int start, int steps, int height) {
        Vector3i position = origin;
        int top = origin.getY() + start;
        for (int y = start; y < height && steps > 0; y++, steps--) {
            if (y < 1) {
                continue;
            }

            position = Vector3i.from(position.getX() + direction.getStepX(), origin.getY() + y, position.getZ() + direction.getStepZ());
            top = position.getY() + (context.placeLog(position) ? 1 : 0);
            attachments.add(new FoliageAttachment(position, 0, false));
        }

        if (top - origin.getY() > 1) {
            Vector3i crown = Vector3i.from(position.getX(), top, position.getZ());
            attachments.add(new FoliageAttachment(crown, 0, false));
            attachments.add(new FoliageAttachment(crown.sub(0, 2, 0), 0, false));
        }
    }
}
