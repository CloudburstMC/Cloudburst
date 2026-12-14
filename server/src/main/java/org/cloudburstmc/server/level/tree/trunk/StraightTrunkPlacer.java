package org.cloudburstmc.server.level.tree.trunk;

import lombok.NoArgsConstructor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.List;

@NoArgsConstructor
public class StraightTrunkPlacer implements TreeTrunkPlacer {

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        context.soil(origin.sub(0, 1, 0));
        for (int y = 0; y < height; y++) {
            context.placeLog(origin.add(0, y, 0));
        }

        return List.of(new FoliageAttachment(origin.add(0, height, 0), 0, false));
    }
}
