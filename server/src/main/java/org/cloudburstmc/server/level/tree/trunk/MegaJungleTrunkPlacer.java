package org.cloudburstmc.server.level.tree.trunk;

import lombok.NoArgsConstructor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

@NoArgsConstructor
public class MegaJungleTrunkPlacer extends GiantTrunkPlacer {

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        List<FoliageAttachment> attachments = new ArrayList<>(super.place(context, origin, height));
        RandomGenerator random = context.random();
        for (int branchHeight = height - 2 - random.nextInt(4); branchHeight > height / 2; branchHeight -= 2 + random.nextInt(4)) {
            float angle = random.nextFloat() * (float) (Math.PI * 2);
            int x = 0;
            int z = 0;
            for (int step = 0; step < 5; step++) {
                x = (int) (1.5f + (float) Math.cos(angle) * step);
                z = (int) (1.5f + (float) Math.sin(angle) * step);
                context.placeLog(origin.add(x, branchHeight - 3 + step / 2, z));
            }

            attachments.add(new FoliageAttachment(origin.add(x, branchHeight, z), -2, false));
        }

        return attachments;
    }
}
