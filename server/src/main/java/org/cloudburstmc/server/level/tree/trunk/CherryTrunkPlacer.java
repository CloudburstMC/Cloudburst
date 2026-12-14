package org.cloudburstmc.server.level.tree.trunk;

import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntRange;
import org.cloudburstmc.server.level.tree.TreePlacementContext;
import org.cloudburstmc.server.level.tree.TreeTrunkPlacer;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

public class CherryTrunkPlacer implements TreeTrunkPlacer {

    private final TreeIntRange branchCount;
    private final TreeIntRange horizontalLength;
    private final TreeIntRange startOffset;
    private final TreeIntRange secondStartOffset;
    private final TreeIntRange endOffset;

    public CherryTrunkPlacer(TreeIntRange branchCount, TreeIntRange horizontalLength, TreeIntRange startOffset, TreeIntRange endOffset) {
        this.branchCount = branchCount;
        this.horizontalLength = horizontalLength;
        this.startOffset = startOffset;
        this.secondStartOffset = new TreeIntRange(startOffset.minimum(), startOffset.maximum() - 1);
        this.endOffset = endOffset;
    }

    @Override
    public List<FoliageAttachment> place(TreePlacementContext context, Vector3i origin, int height) {
        RandomGenerator random = context.random();
        context.soil(origin.sub(0, 1, 0));
        int firstY = Math.max(0, height - 1 + this.startOffset.sample(random));
        int secondY = Math.max(0, height - 1 + this.secondStartOffset.sample(random));
        if (secondY >= firstY) {
            secondY++;
        }

        int count = this.branchCount.sample(random);
        int trunkHeight = count == 3 ? height : count >= 2 ? Math.max(firstY, secondY) + 1 : firstY + 1;
        for (int y = 0; y < trunkHeight; y++) {
            context.placeLog(origin.add(0, y, 0));
        }

        List<FoliageAttachment> attachments = new ArrayList<>();
        if (count == 3) {
            attachments.add(new FoliageAttachment(origin.add(0, trunkHeight, 0), 0, false));
        }

        Direction direction = Direction.Plane.HORIZONTAL.random(random);
        attachments.add(this.branch(context, origin, height, direction, firstY, firstY < trunkHeight - 1));
        if (count >= 2) {
            attachments.add(this.branch(context, origin, height, direction.getOpposite(), secondY, secondY < trunkHeight - 1));
        }

        return attachments;
    }

    private FoliageAttachment branch(TreePlacementContext context, Vector3i origin, int height, Direction direction, int startY, boolean continuesUp) {
        RandomGenerator random = context.random();
        Vector3i position = origin.add(0, startY, 0);
        int endY = height - 1 + this.endOffset.sample(random);
        boolean extend = continuesUp || endY < startY;
        int length = this.horizontalLength.sample(random) + (extend ? 1 : 0);
        Vector3i end = direction.relative(origin, length).add(0, endY, 0);
        for (int i = 0; i < (extend ? 2 : 1); i++) {
            position = direction.relative(position);
            context.placeLog(position, direction.getAxis());
        }

        Direction vertical = end.getY() > position.getY() ? Direction.UP : Direction.DOWN;
        while (!position.equals(end)) {
            int distance = Math.abs(end.getX() - position.getX()) + Math.abs(end.getY() - position.getY()) + Math.abs(end.getZ() - position.getZ());
            float chance = (float) Math.abs(end.getY() - position.getY()) / distance;
            boolean growVertically = random.nextFloat() < chance;
            position = (growVertically ? vertical : direction).relative(position);
            context.placeLog(position, growVertically ? Direction.Axis.Y : direction.getAxis());
        }

        return new FoliageAttachment(end.add(0, 1, 0), 0, false);
    }
}
