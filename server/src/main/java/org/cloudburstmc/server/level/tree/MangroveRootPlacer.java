package org.cloudburstmc.server.level.tree;

import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class MangroveRootPlacer implements TreeRootPlacer {

    private static final int MAX_LENGTH = 15;
    private static final int MAX_WIDTH = 8;

    private final TreeIntProvider trunkOffset;

    @Override
    public Vector3i trunkOrigin(TreePlacementContext context, Vector3i origin) {
        return origin.add(0, this.trunkOffset.sample(context.random()), 0);
    }

    @Override
    public boolean place(TreePlacementContext context, Vector3i origin, Vector3i trunkOrigin) {
        for (int y = origin.getY(); y < trunkOrigin.getY(); y++) {
            if (!this.replaceable(context, Vector3i.from(origin.getX(), y, origin.getZ()))) {
                return false;
            }
        }

        List<Vector3i> roots = new ArrayList<>();
        roots.add(trunkOrigin.sub(0, 1, 0));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vector3i start = direction.relative(trunkOrigin);
            List<Vector3i> branch = new ArrayList<>();
            if (this.cannotPlanRoots(context, start, direction, trunkOrigin, branch, 0)) {
                return false;
            }

            roots.addAll(branch);
            roots.add(start);
        }

        for (Vector3i root : roots) {
            BlockState current = context.read(root);
            if (current != null && (current.getType() == BlockTypes.MUD || current.getType() == BlockTypes.MUDDY_MANGROVE_ROOTS)) {
                context.put(root, BlockStates.MUDDY_MANGROVE_ROOTS);
            } else if (this.replaceable(context, root)) {
                context.put(root, BlockStates.MANGROVE_ROOTS);
                Vector3i above = root.add(0, 1, 0);
                if (context.random().nextFloat() < 0.5f && context.read(above) == BlockStates.AIR) {
                    context.put(above, BlockTypes.MOSS_CARPET.getDefaultState());
                }
            }
        }

        return true;
    }

    private boolean cannotPlanRoots(TreePlacementContext context, Vector3i position, Direction direction, Vector3i origin, List<Vector3i> roots, int depth) {
        if (depth == MAX_LENGTH || roots.size() > MAX_LENGTH) {
            return true;
        }

        for (Vector3i next : this.candidates(context, position, direction, origin)) {
            if (this.replaceable(context, next)) {
                roots.add(next);
                if (this.cannotPlanRoots(context, next, direction, origin, roots, depth + 1)) {
                    return true;
                }
            }
        }

        return false;
    }

    private List<Vector3i> candidates(TreePlacementContext context, Vector3i position, Direction direction, Vector3i origin) {
        int width = Math.abs(position.getX() - origin.getX()) + Math.abs(position.getY() - origin.getY()) + Math.abs(position.getZ() - origin.getZ());
        Vector3i below = position.sub(0, 1, 0);
        Vector3i next = direction.relative(position);
        if (width > MAX_WIDTH - 3 && width <= MAX_WIDTH) {
            return context.random().nextFloat() < 0.2f ? List.of(below, next.sub(0, 1, 0)) : List.of(below);
        }

        if (width > MAX_WIDTH || context.random().nextFloat() < 0.2f) {
            return List.of(below);
        }

        return List.of(context.random().nextBoolean() ? next : below);
    }

    private boolean replaceable(TreePlacementContext context, Vector3i position) {
        BlockState state = context.read(position);
        return state != null && (context.replaceable(position) || state.is(BlockTags.MANGROVE_ROOTS_CAN_GROW_THROUGH));
    }
}
