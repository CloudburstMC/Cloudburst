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
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class LightningRodBlockHandlers {

    private static final int POWERED_TICKS = 8;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            state.withTrait(BlockTraits.FACING_DIRECTION, face);

    public static final ComplexBlockHandler ON_LIGHTNING_HIT = block -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        if (!isPowered(state) && !RedstoneEvents.callBinaryRedstoneChange(block, true)) {
            return;
        }

        level.setBlockState(position, state.withTrait(BlockTraits.IS_POWERED, true), BlockUpdateFlags.DEFAULT);
        updateNeighbours(level, position, state);
        level.scheduleUpdate(position, state.getType(), POWERED_TICKS);

        if (level instanceof CloudLevel cloudLevel) {
            cloudLevel.addLevelEvent(position.toFloat(), LevelEvent.PARTICLE_ELECTRIC_SPARK, 0);
        }
    };

    public static final TickBlockHandler ON_TICK = (block, random) -> {
        BlockState state = block.getState();
        if (isPowered(state) && !RedstoneEvents.callBinaryRedstoneChange(block, false)) {
            return;
        }

        block.getLevel().setBlockState(block.getPosition(), state.withTrait(BlockTraits.IS_POWERED, false), BlockUpdateFlags.DEFAULT);
        updateNeighbours(block.getLevel(), block.getPosition(), state);
    };

    public static final ComplexBlockHandler ON_PLACED = block -> {
        if (isPowered(block.getState()) && !block.getLevel().isUpdateScheduled(block.getPosition(), block.getState().getType())) {
            block.getLevel().scheduleUpdate(block.getPosition(), block.getState().getType(), POWERED_TICKS);
        }
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (isPowered(block.getState())) {
            updateNeighbours(block.getLevel(), block.getPosition(), block.getState());
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) && facing(block.getState()) == direction ? SignalGetter.MAX_SIGNAL : 0;

    private static void updateNeighbours(Level level, Vector3i position, BlockState state) {
        level.updateNeighborsAt(facing(state).getOpposite().relative(position), state.getType());
    }

    private static Direction facing(BlockState state) {
        return state.ensureTrait(BlockTraits.FACING_DIRECTION);
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_POWERED);
    }
}
