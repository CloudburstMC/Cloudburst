package org.cloudburstmc.server.level.tree.trunk;

import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntRange;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class BendingTrunkPlacer implements TreeTrunkPlacer {

    private final int minimumFoliageHeight;
    private final TreeIntRange bendLength;

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        Direction direction = Direction.Plane.HORIZONTAL.random(context.random());
        int logHeight = height - 1;
        Vector3i position = origin;
        context.soil(origin.sub(0, 1, 0));
        List<FoliageAttachment> attachments = new ArrayList<>();

        for (int y = 0; y <= logHeight; y++) {
            if (y + 1 >= logHeight + context.random().nextInt(2)) {
                position = direction.relative(position);
            }

            context.placeLog(position);
            if (y >= this.minimumFoliageHeight) {
                attachments.add(new FoliageAttachment(position, 0, false));
            }

            position = position.add(0, 1, 0);
        }

        int length = this.bendLength.sample(context.random());
        for (int i = 0; i <= length; i++) {
            context.placeLog(position);
            attachments.add(new FoliageAttachment(position, 0, false));
            position = direction.relative(position);
        }

        return attachments;
    }
}
