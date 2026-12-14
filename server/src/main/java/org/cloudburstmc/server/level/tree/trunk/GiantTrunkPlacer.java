package org.cloudburstmc.server.level.tree.trunk;

import lombok.NoArgsConstructor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.List;

@NoArgsConstructor
public class GiantTrunkPlacer implements TreeTrunkPlacer {

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                context.soil(origin.add(x, -1, z));
            }
        }

        for (int y = 0; y < height; y++) {
            context.placeLog(origin.add(0, y, 0));
            if (y < height - 1) {
                context.placeLog(origin.add(1, y, 0));
                context.placeLog(origin.add(1, y, 1));
                context.placeLog(origin.add(0, y, 1));
            }
        }

        return List.of(new FoliageAttachment(origin.add(0, height, 0), 0, true));
    }
}
