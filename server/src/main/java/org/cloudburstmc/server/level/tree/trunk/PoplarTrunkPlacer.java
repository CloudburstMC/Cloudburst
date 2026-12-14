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
public class PoplarTrunkPlacer implements TreeTrunkPlacer {

    private final TreeIntProvider trunkAboveBranches;
    private final TreeIntProvider branchCount;

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        context.soil(origin.sub(0, 1, 0));
        int foliageHeight = height - this.trunkAboveBranches.sample(context.random());
        for (int y = 0; y < height; y++) {
            context.placeLog(origin.add(0, y, 0));
            List<Direction> directions = new ArrayList<>(List.of(Direction.values()));
            for (int i = directions.size() - 1; i > 0; i--) {
                int selected = context.random().nextInt(i + 1);
                Direction previous = directions.set(i, directions.get(selected));
                directions.set(selected, previous);
            }

            if (foliageHeight - 1 == y) {
                List<Direction> horizontal = directions.stream().filter(direction -> direction.getAxis().isHorizontal()).toList();
                int count = this.branchCount.sample(context.random());
                for (int i = 0; i < count; i++) {
                    Direction direction = horizontal.get(i);
                    context.placeLog(direction.relative(origin.add(0, y, 0)), direction.getAxis());
                }
            }
        }

        return List.of(new FoliageAttachment(origin.add(0, foliageHeight, 0), 0, false));
    }
}
