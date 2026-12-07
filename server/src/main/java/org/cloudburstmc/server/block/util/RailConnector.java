package org.cloudburstmc.server.block.util;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.RailDirection;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class RailConnector {

    private static final Direction[] HORIZONTALS = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public static RailDirection getDirection(BlockState state) {
        if (state.getTraits().containsKey(BlockTraits.RAIL_DIRECTION)) {
            return (RailDirection) state.getTraits().get(BlockTraits.RAIL_DIRECTION);
        }

        if (state.getTraits().containsKey(BlockTraits.SIMPLE_RAIL_DIRECTION)) {
            return (RailDirection) state.getTraits().get(BlockTraits.SIMPLE_RAIL_DIRECTION);
        }

        return RailDirection.NORTH_SOUTH;
    }

    public static BlockState applyDirection(BlockState state, RailDirection direction) {
        if (direction.isCurved() && isStraight(state)) {
            throw new IllegalStateException("Attempted to apply curved direction " + direction + " to straight-only block " + state.getType().getId());
        }

        if (state.getTraits().containsKey(BlockTraits.RAIL_DIRECTION)) {
            return state.withTrait(BlockTraits.RAIL_DIRECTION, direction);
        }

        if (state.getTraits().containsKey(BlockTraits.SIMPLE_RAIL_DIRECTION)) {
            return state.withTrait(BlockTraits.SIMPLE_RAIL_DIRECTION, direction);
        }

        return state;
    }

    public static boolean isRail(BlockState state) {
        return state.is(BlockTags.RAIL);
    }

    /**
     * Checks whether a rail only takes straight shapes, which is every rail without the full rail
     * direction trait.
     *
     * @param state the rail state
     * @return whether the rail cannot curve
     */
    public static boolean isStraight(BlockState state) {
        return !state.getTraits().containsKey(BlockTraits.RAIL_DIRECTION);
    }

    /**
     * Recomputes the shape of a rail from the rails around it and connects those rails back.
     *
     * @param level    the level
     * @param pos      the rail position
     * @param state    the rail state
     * @param first    whether the rail was just placed, which stores and connects it even when
     *                 its shape is unchanged
     * @return the updated rail state
     */
    public static BlockState updateDir(Level level, Vector3i pos, BlockState state, boolean first) {
        RailStateCtx ctx = new RailStateCtx(level, pos, state, getDirection(state));
        ctx.place(level.hasNeighborSignal(pos), first, getDirection(state));
        return ctx.state;
    }

    /**
     * Counts the horizontal neighbors that hold a rail at the same height, one above or one
     * below.
     *
     * @param level the level
     * @param pos   the rail position
     * @return the number of neighboring rails
     */
    public static int countPotentialConnections(Level level, Vector3i pos) {
        int count = 0;
        for (Direction direction : HORIZONTALS) {
            if (hasRail(level, direction.relative(pos))) {
                count++;
            }
        }

        return count;
    }

    /**
     * Returns the positions a rail of the given state points at.
     *
     * @param pos   the rail position
     * @param state the rail state
     * @return the connected positions
     */
    public static List<Vector3i> connections(Vector3i pos, BlockState state) {
        List<Vector3i> connections = new ArrayList<>(2);
        addConnections(connections, pos, getDirection(state));
        return connections;
    }

    private static boolean hasRail(Level level, Vector3i pos) {
        return isRail(level.getBlockState(pos)) || isRail(level.getBlockState(pos.add(0, 1, 0))) || isRail(level.getBlockState(pos.add(0, -1, 0)));
    }

    private static void addConnections(List<Vector3i> connections, Vector3i pos, RailDirection direction) {
        switch (direction) {
            case NORTH_SOUTH -> {
                connections.add(pos.add(0, 0, -1));
                connections.add(pos.add(0, 0, 1));
            }
            case EAST_WEST -> {
                connections.add(pos.add(-1, 0, 0));
                connections.add(pos.add(1, 0, 0));
            }
            case ASCENDING_EAST -> {
                connections.add(pos.add(-1, 0, 0));
                connections.add(pos.add(1, 1, 0));
            }
            case ASCENDING_WEST -> {
                connections.add(pos.add(-1, 1, 0));
                connections.add(pos.add(1, 0, 0));
            }
            case ASCENDING_NORTH -> {
                connections.add(pos.add(0, 1, -1));
                connections.add(pos.add(0, 0, 1));
            }
            case ASCENDING_SOUTH -> {
                connections.add(pos.add(0, 0, -1));
                connections.add(pos.add(0, 1, 1));
            }
            case SOUTH_EAST -> {
                connections.add(pos.add(1, 0, 0));
                connections.add(pos.add(0, 0, 1));
            }
            case SOUTH_WEST -> {
                connections.add(pos.add(-1, 0, 0));
                connections.add(pos.add(0, 0, 1));
            }
            case NORTH_WEST -> {
                connections.add(pos.add(-1, 0, 0));
                connections.add(pos.add(0, 0, -1));
            }
            case NORTH_EAST -> {
                connections.add(pos.add(1, 0, 0));
                connections.add(pos.add(0, 0, -1));
            }
        }
    }

    private static final class RailStateCtx {
        private final Level level;
        private final Vector3i pos;
        private final boolean isStraight;
        private final List<Vector3i> connections = new ArrayList<>();
        private BlockState state;

        RailStateCtx(Level level, Vector3i pos, BlockState state, RailDirection direction) {
            this.level = level;
            this.pos = pos;
            this.state = state;
            this.isStraight = isStraight(state);
            updateConnections(direction);
        }

        private void updateConnections(RailDirection direction) {
            connections.clear();
            addConnections(connections, pos, direction);
        }

        private void removeSoftConnections() {
            for (int i = 0; i < connections.size(); i++) {
                RailStateCtx rail = getRail(connections.get(i));
                if (rail != null && rail.connectsTo(this)) {
                    connections.set(i, rail.pos);
                } else {
                    connections.remove(i--);
                }
            }
        }

        private boolean connectsTo(RailStateCtx other) {
            return hasConnection(other.pos);
        }

        private boolean hasConnection(Vector3i railPos) {
            for (Vector3i c : connections) {
                if (c.getX() == railPos.getX() && c.getZ() == railPos.getZ()) return true;
            }
            return false;
        }

        private boolean canConnectTo(RailStateCtx rail) {
            return connectsTo(rail) || connections.size() != 2;
        }

        private RailDirection promoteToAscending(RailDirection shape, Vector3i north, Vector3i south, Vector3i west, Vector3i east) {
            if (shape == RailDirection.NORTH_SOUTH) {
                if (isRail(level.getBlockState(north.getX(), north.getY() + 1, north.getZ()))) {
                    shape = RailDirection.ASCENDING_NORTH;
                }

                if (isRail(level.getBlockState(south.getX(), south.getY() + 1, south.getZ()))) {
                    shape = RailDirection.ASCENDING_SOUTH;
                }
            }

            if (shape == RailDirection.EAST_WEST) {
                if (isRail(level.getBlockState(east.getX(), east.getY() + 1, east.getZ()))) {
                    shape = RailDirection.ASCENDING_EAST;
                }

                if (isRail(level.getBlockState(west.getX(), west.getY() + 1, west.getZ()))) {
                    shape = RailDirection.ASCENDING_WEST;
                }
            }

            return shape;
        }

        private void connectTo(RailStateCtx rail) {
            connections.add(rail.pos);
            Vector3i north = pos.add(0, 0, -1);
            Vector3i south = pos.add(0, 0, 1);
            Vector3i west = pos.add(-1, 0, 0);
            Vector3i east = pos.add(1, 0, 0);

            boolean n = hasConnection(north);
            boolean s = hasConnection(south);
            boolean w = hasConnection(west);
            boolean e = hasConnection(east);

            RailDirection shape = null;
            if (n || s) {
                shape = RailDirection.NORTH_SOUTH;
            }

            if (w || e) {
                shape = RailDirection.EAST_WEST;
            }

            if (!isStraight) {
                if (s && e && !n && !w) {
                    shape = RailDirection.SOUTH_EAST;
                }

                if (s && w && !n && !e) {
                    shape = RailDirection.SOUTH_WEST;
                }

                if (n && w && !s && !e) {
                    shape = RailDirection.NORTH_WEST;
                }

                if (n && e && !s && !w) {
                    shape = RailDirection.NORTH_EAST;
                }
            }

            if (shape != null) {
                shape = promoteToAscending(shape, north, south, west, east);
            }

            if (shape == null) {
                shape = RailDirection.NORTH_SOUTH;
            }

            state = applyDirection(state, shape);
            level.setBlockState(pos, state, BlockUpdateFlags.DEFAULT);
        }

        private boolean hasNeighborRail(Vector3i neighborPos) {
            RailStateCtx neighbor = getRail(neighborPos);
            if (neighbor == null) {
                return false;
            }

            neighbor.removeSoftConnections();
            return neighbor.canConnectTo(this);
        }

        void place(boolean hasSignal, boolean first, RailDirection defaultShape) {
            Vector3i north = pos.add(0, 0, -1);
            Vector3i south = pos.add(0, 0, 1);
            Vector3i west = pos.add(-1, 0, 0);
            Vector3i east = pos.add(1, 0, 0);

            boolean n = hasNeighborRail(north);
            boolean s = hasNeighborRail(south);
            boolean w = hasNeighborRail(west);
            boolean e = hasNeighborRail(east);

            RailDirection shape = null;
            boolean northOrSouth = n || s;
            boolean westOrEast = w || e;

            if (northOrSouth && !westOrEast) {
                shape = RailDirection.NORTH_SOUTH;
            }

            if (westOrEast && !northOrSouth) {
                shape = RailDirection.EAST_WEST;
            }

            boolean se = s && e;
            boolean sw = s && w;
            boolean ne = n && e;
            boolean nw = n && w;

            if (!isStraight) {
                if (se && !n && !w) {
                    shape = RailDirection.SOUTH_EAST;
                }

                if (sw && !n && !e) {
                    shape = RailDirection.SOUTH_WEST;
                }

                if (nw && !s && !e) {
                    shape = RailDirection.NORTH_WEST;
                }

                if (ne && !s && !w) {
                    shape = RailDirection.NORTH_EAST;
                }
            }

            if (shape == null) {
                if (northOrSouth) {
                    shape = defaultShape;
                }

                if (!isStraight) {
                    if (hasSignal) {
                        if (se) {
                            shape = RailDirection.SOUTH_EAST;
                        }

                        if (sw) {
                            shape = RailDirection.SOUTH_WEST;
                        }

                        if (ne) {
                            shape = RailDirection.NORTH_EAST;
                        }

                        if (nw) {
                            shape = RailDirection.NORTH_WEST;
                        }
                    } else {
                        if (nw) {
                            shape = RailDirection.NORTH_WEST;
                        }

                        if (ne) {
                            shape = RailDirection.NORTH_EAST;
                        }

                        if (sw) {
                            shape = RailDirection.SOUTH_WEST;
                        }

                        if (se) {
                            shape = RailDirection.SOUTH_EAST;
                        }
                    }
                }
            }

            if (shape != null) {
                shape = promoteToAscending(shape, north, south, west, east);
            }

            if (shape == null) {
                shape = defaultShape;
            }

            updateConnections(shape);
            state = applyDirection(state, shape);

            BlockState worldState = level.getBlockState(pos.getX(), pos.getY(), pos.getZ());
            if (first || worldState != state) {
                level.setBlockState(pos, state, BlockUpdateFlags.DEFAULT);

                for (Vector3i connPos : connections) {
                    RailStateCtx neighbor = getRail(connPos);
                    if (neighbor != null) {
                        neighbor.removeSoftConnections();
                        if (neighbor.canConnectTo(this)) {
                            neighbor.connectTo(this);
                        }
                    }
                }
            }
        }

        private RailStateCtx getRail(Vector3i targetPos) {
            BlockState state = level.getBlockState(targetPos.getX(), targetPos.getY(), targetPos.getZ());
            if (isRail(state)) {
                return new RailStateCtx(level, targetPos, state, getDirection(state));
            }

            Vector3i up = targetPos.add(0, 1, 0);
            state = level.getBlockState(up.getX(), up.getY(), up.getZ());
            if (isRail(state)) {
                return new RailStateCtx(level, up, state, getDirection(state));
            }

            Vector3i down = targetPos.add(0, -1, 0);
            state = level.getBlockState(down.getX(), down.getY(), down.getZ());
            if (isRail(state)) {
                return new RailStateCtx(level, down, state, getDirection(state));
            }

            return null;
        }
    }
}
