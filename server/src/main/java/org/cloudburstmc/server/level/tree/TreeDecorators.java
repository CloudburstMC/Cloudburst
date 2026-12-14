package org.cloudburstmc.server.level.tree;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.CloudBlockConnections;
import org.cloudburstmc.server.blockentity.BeehiveBlockEntity;

import java.util.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class TreeDecorators {

    private static final List<Direction> VINE_SIDES = List.of(Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);

    public static TreeDecorator beeNest(float chance) {
        return context -> {
            List<Vector3i> logs = sorted(context.logs());
            if (logs.isEmpty() || context.random().nextFloat() >= chance) {
                return;
            }

            List<Vector3i> leaves = sorted(context.foliage());
            int y = leaves.isEmpty() ? Math.min(logs.getFirst().getY() + 1 + context.random().nextInt(3), logs.getLast().getY()) : Math.max(leaves.getFirst().getY() - 1, logs.getFirst().getY() + 1);
            List<Vector3i> candidates = new ArrayList<>();
            for (Vector3i log : logs) {
                if (log.getY() == y) {
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        if (side != Direction.NORTH) {
                            candidates.add(side.relative(log));
                        }
                    }
                }
            }

            shuffle(context, candidates);
            for (Vector3i position : candidates) {
                if (air(context, position) && air(context, Direction.SOUTH.relative(position))) {
                    context.put(position, BlockStates.BEE_NEST.withTrait(BlockTraits.DIRECTION, Direction.SOUTH), BeehiveBlockEntity.generatedSnapshot(context.random()));
                    return;
                }
            }
        };
    }

    public static TreeDecorator leafVines(float chance) {
        return context -> {
            for (Vector3i leaf : sorted(context.foliage())) {
                for (Direction side : VINE_SIDES) {
                    if (context.random().nextFloat() >= chance) {
                        continue;
                    }

                    Vector3i position = side.relative(leaf);
                    for (int length = 0; length <= 4 && air(context, position); length++) {
                        vine(context, position, side.getOpposite());
                        position = position.sub(0, 1, 0);
                    }
                }
            }
        };
    }

    public static TreeDecorator podzol() {
        return context -> {
            List<Vector3i> logs = sorted(context.logs());
            if (logs.isEmpty()) {
                return;
            }

            int bottom = logs.getFirst().getY();
            for (Vector3i log : logs) {
                if (log.getY() != bottom) {
                    break;
                }

                podzolCircle(context, log.add(-1, 0, -1));
                podzolCircle(context, log.add(2, 0, -1));
                podzolCircle(context, log.add(-1, 0, 2));
                podzolCircle(context, log.add(2, 0, 2));
                for (int attempt = 0; attempt < 5; attempt++) {
                    int offset = context.random().nextInt(64);
                    int x = offset % 8;
                    int z = offset / 8;
                    if (x == 0 || x == 7 || z == 0 || z == 7) {
                        podzolCircle(context, log.add(x - 3, 0, z - 3));
                    }
                }
            }
        };
    }

    public static TreeDecorator propagules() {
        return context -> {
            List<Vector3i> leaves = new ArrayList<>(sorted(context.foliage()));
            shuffle(context, leaves);
            Set<Vector3i> excluded = new HashSet<>();
            for (Vector3i leaf : leaves) {
                Vector3i below = leaf.sub(0, 1, 0);
                if (excluded.contains(below) || context.random().nextFloat() >= 0.14f || !air(context, below) || !air(context, below.sub(0, 1, 0))) {
                    continue;
                }

                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        excluded.add(below.add(x, 0, z));
                    }
                }

                context.put(below, BlockStates.MANGROVE_PROPAGULE.withTrait(BlockTraits.IS_HANGING, true)
                        .withTrait(BlockTraits.PROPAGULE_STAGE, context.random().nextInt(5)));
            }
        };
    }

    public static TreeDecorator shelfMushrooms(float chance) {
        return context -> {
            if (context.random().nextFloat() >= chance) {
                return;
            }

            List<Vector3i> logs = sorted(context.logs());
            if (logs.isEmpty()) {
                return;
            }

            Direction first = Direction.Plane.HORIZONTAL.random(context.random());
            int base = logs.getFirst().getY();
            for (Vector3i log : logs) {
                if (log.getY() < base + 1 || log.getY() > base + 4) {
                    continue;
                }

                for (Direction facing : List.of(first, first.rotateClockwise())) {
                    if (context.random().nextFloat() > 0.25f) {
                        continue;
                    }

                    Vector3i position = facing.relative(log);
                    BlockState state = context.read(position);
                    BlockState below = context.read(position.sub(0, 1, 0));
                    if (state == null || below == null || !state.is(BlockTags.REPLACEABLE) || below.getType() == BlockTypes.SHELF_MUSHROOM || waterNearby(context, position)) {
                        continue;
                    }

                    context.put(position, BlockTypes.SHELF_MUSHROOM.getDefaultState()
                            .withTrait(BlockTraits.CARDINAL_DIRECTION, facing.getCardinalDirection())
                            .withTrait(BlockTraits.SHELF_MUSHROOM_GROWTH, context.random().nextInt(2)));
                    break;
                }
            }
        };
    }

    public static TreeDecorator trunkVines() {
        return context -> {
            for (Vector3i log : sorted(context.logs())) {
                for (Direction side : VINE_SIDES) {
                    if (context.random().nextInt(3) > 0 && air(context, side.relative(log))) {
                        vine(context, side.relative(log), side.getOpposite());
                    }
                }
            }
        };
    }

    private static boolean air(TreePlacementContext context, Vector3i position) {
        return context.read(position) == BlockStates.AIR;
    }

    private static void podzolCircle(TreePlacementContext context, Vector3i origin) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) == 2 && Math.abs(z) == 2) {
                    continue;
                }

                for (int y = 2; y >= -3; y--) {
                    Vector3i position = origin.add(x, y, z);
                    BlockState state = context.read(position);
                    if (state == null) {
                        break;
                    }

                    if (state.is(BlockTags.BENEATH_TREE_PODZOL_REPLACEABLE)) {
                        context.put(position, BlockStates.PODZOL);
                        break;
                    }

                    if (state != BlockStates.AIR && y < 0) {
                        break;
                    }
                }
            }
        }
    }

    private static void shuffle(TreePlacementContext context, List<Vector3i> positions) {
        for (int i = positions.size(); i > 1; i--) {
            int index = context.random().nextInt(i);
            Vector3i previous = positions.set(i - 1, positions.get(index));
            positions.set(index, previous);
        }
    }

    private static List<Vector3i> sorted(Set<Vector3i> positions) {
        return positions.stream().sorted(Comparator.comparingInt(Vector3i::getY)).toList();
    }

    private static void vine(TreePlacementContext context, Vector3i position, Direction support) {
        context.put(position, BlockStates.VINE.withTrait(BlockTraits.VINE_DIRECTION_BITS, CloudBlockConnections.VINE_BITS.get(support)));
    }

    private static boolean waterNearby(TreePlacementContext context, Vector3i position) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockState neighbor = context.read(direction.relative(position));
            if (neighbor == null || neighbor.getType() == BlockTypes.WATER || neighbor.getType() == BlockTypes.FLOWING_WATER) {
                return true;
            }
        }

        BlockState state = context.read(position);
        return state == null || state.getType() == BlockTypes.WATER || state.getType() == BlockTypes.FLOWING_WATER;
    }
}
