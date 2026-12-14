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
public class ForkingTrunkPlacer implements TreeTrunkPlacer {

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        RandomGenerator random = context.random();
        context.soil(origin.sub(0, 1, 0));
        List<FoliageAttachment> attachments = new ArrayList<>();
        Direction lean = Direction.Plane.HORIZONTAL.random(random);
        int leanHeight = height - random.nextInt(4) - 1;
        int leanSteps = 3 - random.nextInt(3);
        int x = origin.getX();
        int z = origin.getZ();
        Integer endY = null;

        for (int y = 0; y < height; y++) {
            if (y >= leanHeight && leanSteps > 0) {
                x += lean.getStepX();
                z += lean.getStepZ();
                leanSteps--;
            }

            if (context.placeLog(Vector3i.from(x, origin.getY() + y, z))) {
                endY = origin.getY() + y + 1;
            }
        }

        if (endY != null) {
            attachments.add(new FoliageAttachment(Vector3i.from(x, endY, z), 1, false));
        }

        x = origin.getX();
        z = origin.getZ();
        Direction branch = Direction.Plane.HORIZONTAL.random(random);
        if (branch != lean) {
            int branchHeight = leanHeight - random.nextInt(2) - 1;
            int branchSteps = 1 + random.nextInt(3);
            endY = null;

            for (int y = branchHeight; y < height && branchSteps > 0; y++, branchSteps--) {
                if (y >= 1) {
                    x += branch.getStepX();
                    z += branch.getStepZ();
                    if (context.placeLog(Vector3i.from(x, origin.getY() + y, z))) {
                        endY = origin.getY() + y + 1;
                    }
                }
            }

            if (endY != null) {
                attachments.add(new FoliageAttachment(Vector3i.from(x, endY, z), 0, false));
            }
        }

        return attachments;
    }
}
