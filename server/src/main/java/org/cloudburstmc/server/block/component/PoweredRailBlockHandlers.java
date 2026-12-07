package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.RailDirection;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.RailConnector;
import org.cloudburstmc.server.event.RedstoneEvents;

@UtilityClass
public class PoweredRailBlockHandlers {

    private static final int MAX_SEARCH_DEPTH = 8;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = RailBlockHandlers.neighborChanged((block, source, movedByPiston) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean powered = state.ensureTrait(BlockTraits.IS_POWERED);
        boolean shouldPower = level.hasNeighborSignal(position)
                || findPoweredRailSignal(level, position, state, true, 0)
                || findPoweredRailSignal(level, position, state, false, 0);
        if (shouldPower == powered || !RedstoneEvents.callBinaryRedstoneChange(block, shouldPower)) {
            return;
        }

        level.setBlockState(position, state.withTrait(BlockTraits.IS_POWERED, shouldPower), BlockUpdateFlags.DEFAULT);
        level.updateNeighborsAt(Direction.DOWN.relative(position), state.getType());
        if (RailConnector.getDirection(state).isAscending()) {
            level.updateNeighborsAt(Direction.UP.relative(position), state.getType());
        }
    });

    private static boolean findPoweredRailSignal(Level level, Vector3i position, BlockState state, boolean forward, int depth) {
        if (depth >= MAX_SEARCH_DEPTH) {
            return false;
        }

        int x = position.getX();
        int y = position.getY();
        int z = position.getZ();
        boolean checkBelow = true;
        RailDirection shape = RailConnector.getDirection(state);
        switch (shape) {
            case NORTH_SOUTH -> z += forward ? 1 : -1;
            case EAST_WEST -> x += forward ? -1 : 1;
            case ASCENDING_EAST -> {
                if (forward) {
                    x--;
                } else {
                    x++;
                    y++;
                    checkBelow = false;
                }

                shape = RailDirection.EAST_WEST;
            }
            case ASCENDING_WEST -> {
                if (forward) {
                    x--;
                    y++;
                    checkBelow = false;
                } else {
                    x++;
                }

                shape = RailDirection.EAST_WEST;
            }
            case ASCENDING_NORTH -> {
                if (forward) {
                    z++;
                } else {
                    z--;
                    y++;
                    checkBelow = false;
                }

                shape = RailDirection.NORTH_SOUTH;
            }
            case ASCENDING_SOUTH -> {
                if (forward) {
                    z++;
                    y++;
                    checkBelow = false;
                } else {
                    z--;
                }

                shape = RailDirection.NORTH_SOUTH;
            }
            default -> {
            }
        }

        return isSameRailWithPower(level, Vector3i.from(x, y, z), state, forward, depth, shape)
                || checkBelow && isSameRailWithPower(level, Vector3i.from(x, y - 1, z), state, forward, depth, shape);
    }

    private static boolean isSameRailWithPower(Level level, Vector3i position, BlockState origin, boolean forward, int depth, RailDirection direction) {
        BlockState state = level.getBlockState(position);
        if (state.getType() != origin.getType()) {
            return false;
        }

        RailDirection shape = RailConnector.getDirection(state);
        if (direction == RailDirection.EAST_WEST && (shape == RailDirection.NORTH_SOUTH || shape == RailDirection.ASCENDING_NORTH || shape == RailDirection.ASCENDING_SOUTH)) {
            return false;
        }

        if (direction == RailDirection.NORTH_SOUTH && (shape == RailDirection.EAST_WEST || shape == RailDirection.ASCENDING_EAST || shape == RailDirection.ASCENDING_WEST)) {
            return false;
        }

        if (!state.ensureTrait(BlockTraits.IS_POWERED)) {
            return false;
        }

        return level.hasNeighborSignal(position) || findPoweredRailSignal(level, position, state, forward, depth + 1);
    }
}
