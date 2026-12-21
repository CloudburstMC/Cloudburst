package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.event.RedstoneEvents;

@UtilityClass
public class ObserverBlockHandlers {

    private static final int PULSE_TICKS = 2;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, _, _) -> player == null
            ? state
            : state.withTrait(BlockTraits.FACING_DIRECTION, PlacementSupport.facingToward(player, block.getPosition()).getOpposite());

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = block.getState();
        if (facing(state) == direction && !isPowered(state) && !block.getLevel().isUpdateScheduled(block.getPosition(), state.getType())) {
            block.getLevel().scheduleUpdate(block.getPosition(), state.getType(), PULSE_TICKS);
        }

        return state;
    };

    public static final TickBlockHandler ON_TICK = (block, random) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        if (isPowered(state)) {
            if (!RedstoneEvents.callBinaryRedstoneChange(block, false)) {
                return;
            }

            level.setBlockState(position, state.withTrait(BlockTraits.IS_POWERED, false), BlockUpdateFlags.CLIENTS);
        } else {
            if (!RedstoneEvents.callBinaryRedstoneChange(block, true)) {
                return;
            }

            level.setBlockState(position, state.withTrait(BlockTraits.IS_POWERED, true), BlockUpdateFlags.CLIENTS);
            level.scheduleUpdate(position, state.getType(), PULSE_TICKS);
        }

        updateNeighborsInFront(level, position, state);
    };

    public static final ComplexBlockHandler ON_PLACED = block -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        if (isPowered(state) && !level.isUpdateScheduled(position, state.getType())) {
            BlockState unpowered = state.withTrait(BlockTraits.IS_POWERED, false);
            level.setBlockState(position, unpowered, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);
            updateNeighborsInFront(level, position, unpowered);
        }
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        Level level = block.getLevel();
        BlockState state = block.getState();
        if (isPowered(state) && level.isUpdateScheduled(block.getPosition(), state.getType())) {
            updateNeighborsInFront(level, block.getPosition(), state.withTrait(BlockTraits.IS_POWERED, false));
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            facing(block.getState()) == direction && isPowered(block.getState()) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneConnectionHandler CONNECTS_TO_REDSTONE_WIRE = (block, direction) ->
            direction == facing(block.getState());

    private static void updateNeighborsInFront(Level level, Vector3i position, BlockState state) {
        Direction direction = facing(state);
        Vector3i back = direction.getOpposite().relative(position);
        level.neighborChanged(back, state.getType());
        level.updateNeighborsAtExceptFromFacing(back, state.getType(), direction);
    }

    private static Direction facing(BlockState state) {
        return state.ensureTrait(BlockTraits.FACING_DIRECTION);
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_POWERED);
    }
}
