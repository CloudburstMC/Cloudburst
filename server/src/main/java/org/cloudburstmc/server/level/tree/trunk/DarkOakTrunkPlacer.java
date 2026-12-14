package org.cloudburstmc.server.level.tree.trunk;

import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

@NoArgsConstructor
public class DarkOakTrunkPlacer implements TreeTrunkPlacer {

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        RandomGenerator random = context.random();
        List<FoliageAttachment> attachments = new ArrayList<>();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                context.soil(origin.add(x, -1, z));
            }
        }

        Direction lean = Direction.Plane.HORIZONTAL.random(random);
        int leanHeight = height - random.nextInt(4);
        int leanSteps = 2 - random.nextInt(3);
        int x = origin.getX();
        int z = origin.getZ();
        int endY = origin.getY() + height - 1;

        for (int y = 0; y < height; y++) {
            if (y >= leanHeight && leanSteps > 0) {
                x += lean.getStepX();
                z += lean.getStepZ();
                leanSteps--;
            }

            Vector3i position = Vector3i.from(x, origin.getY() + y, z);
            BlockState current = context.read(position);
            if (current == BlockStates.AIR || current != null && current.is(BlockTags.LEAVES)) {
                context.placeLog(position);
                context.placeLog(position.add(1, 0, 0));
                context.placeLog(position.add(0, 0, 1));
                context.placeLog(position.add(1, 0, 1));
            }
        }

        attachments.add(new FoliageAttachment(Vector3i.from(x, endY, z), 0, true));
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                if ((dx < 0 || dx > 1 || dz < 0 || dz > 1) && random.nextInt(3) == 0) {
                    int length = random.nextInt(3) + 2;
                    for (int y = 0; y < length; y++) {
                        context.placeLog(Vector3i.from(origin.getX() + dx, endY - y - 1, origin.getZ() + dz));
                    }

                    attachments.add(new FoliageAttachment(Vector3i.from(origin.getX() + dx, endY, origin.getZ() + dz), 0, false));
                }
            }
        }

        return attachments;
    }
}
