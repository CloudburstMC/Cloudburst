package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.RailDirection;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.block.util.RailConnector;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

@UtilityClass
public class RailBlockHandlers {

    private static final int CURVE_JUNCTION_CONNECTIONS = 3;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, clickPosition) -> {
        if (player == null) {
            return state;
        }

        Direction direction = player.getHorizontalDirection();
        boolean eastWest = direction == Direction.EAST || direction == Direction.WEST;
        return RailConnector.applyDirection(state, eastWest ? RailDirection.EAST_WEST : RailDirection.NORTH_SOUTH);
    };

    public static final SurviveBlockHandler CAN_SURVIVE = block ->
            BlockSupport.canSupportRigidBlock(block.getLevel(), Direction.DOWN.relative(block.getPosition()));

    public static final BlockAddedHandler ON_ADDED = (block, oldState, movedByPiston) -> {
        if (!CloudBlockRegistry.get().sameBlock(oldState.getType(), block.getState().getType())) {
            updateState(block);
        }
    };

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = neighborChanged((block, source, movedByPiston) -> {
        if (isSignalSource(block.getLevel(), source) && RailConnector.countPotentialConnections(block.getLevel(), block.getPosition()) == CURVE_JUNCTION_CONNECTIONS) {
            RailConnector.updateDir(block.getLevel(), block.getPosition(), block.getState(), false);
        }
    });

    public static NeighborBlockHandler neighborChanged(NeighborBlockHandler updateState) {
        return (block, source, movedByPiston) -> {
            if (shouldBeRemoved(block.getLevel(), block.getPosition(), RailConnector.getDirection(block.getState()))) {
                block.getLevel().breakBlock(block.getPosition());
                return;
            }

            updateState.execute(block, source, movedByPiston);
        };
    }

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (movedByPiston) {
            return;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        if (RailConnector.getDirection(state).isAscending()) {
            level.updateNeighborsAt(Direction.UP.relative(position), state.getType());
        }

        if (RailConnector.isStraight(state)) {
            level.updateNeighborsAt(position, state.getType());
            level.updateNeighborsAt(Direction.DOWN.relative(position), state.getType());
        }
    };

    static BlockState updateState(Block block) {
        BlockState state = RailConnector.updateDir(block.getLevel(), block.getPosition(), block.getState(), true);
        if (RailConnector.isStraight(state)) {
            block.getLevel().neighborChanged(block.getPosition(), state.getType());
        }

        return state;
    }

    private static boolean shouldBeRemoved(Level level, Vector3i position, RailDirection direction) {
        if (!BlockSupport.canSupportRigidBlock(level, Direction.DOWN.relative(position))) {
            return true;
        }

        Direction raised = direction.ascendingDirection();
        return raised != null && !BlockSupport.canSupportRigidBlock(level, raised.relative(position));
    }

    private static boolean isSignalSource(Level level, BlockType source) {
        return source != null && level.getServer().getBlockRegistry()
                .requireComponent(source, BlockComponents.IS_SIGNAL_SOURCE).execute(source.getDefaultState());
    }
}
