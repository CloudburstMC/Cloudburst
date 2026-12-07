package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.block.util.TripwireCalculator;

@UtilityClass
public class TripwireHookBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            face.getAxis().isHorizontal() ? state.withTrait(BlockTraits.DIRECTION, face) : null;

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        Direction facing = facing(block.getState());
        return facing.getAxis().isHorizontal() && PlacementSupport.hasFullFaceSupport(block.getLevel(), block.getPosition(), facing);
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) ->
            direction.getOpposite() == facing(block.getState()) && !CAN_SURVIVE.execute(block)
                    ? BlockStates.AIR : block.getState();

    public static PlaceBlockHandler place(TripwireCalculator tripwire) {
        return (state, block, player, face, click) -> {
            if (!block.getLevel().setBlockState(block.getPosition(), state, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE)) {
                return false;
            }

            tripwire.calculateState(block.getLevel(), block.getPosition(), state, false, false, -1, null);
            return true;
        };
    }

    public static TickBlockHandler tick(TripwireCalculator tripwire) {
        return (block, random) -> tripwire.calculateState(block.getLevel(), block.getPosition(), block.getState(), false, true, -1, null);
    }

    public static BlockRemovedHandler remove(TripwireCalculator tripwire) {
        return (block, movedByPiston) -> {
            if (!movedByPiston) {
                tripwire.onRemoved(block.getLevel(), block.getPosition(), block.getState());
            }
        };
    }

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) && facing(block.getState()) == direction ? SignalGetter.MAX_SIGNAL : 0;

    private static Direction facing(BlockState state) {
        return state.ensureTrait(BlockTraits.DIRECTION);
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_POWERED);
    }
}
