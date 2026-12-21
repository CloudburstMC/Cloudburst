package org.cloudburstmc.server.block.component;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.api.item.ItemStack;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class ButtonBlockHandlers {

    public static final int WOODEN_PRESS_TICKS = 30;
    public static final int STONE_PRESS_TICKS = 20;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            state.withTrait(BlockTraits.FACING_DIRECTION, face);

    public static final SurviveBlockHandler CAN_SURVIVE = block ->
            PlacementSupport.hasFullFaceSupport(block.getLevel(), block.getPosition(), connectedDirection(block.getState()));

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) ->
            direction == connectedDirection(block.getState()).getOpposite() && !CAN_SURVIVE.execute(block)
                    ? BlockStates.AIR : block.getState();

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        BlockState state = block.getState();
        if (isPowered(state) || !RedstoneEvents.callBinaryRedstoneChange(block, true)) {
            return UseResult.CONSUME;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState pressed = state.withTrait(BlockTraits.IS_BUTTON_PRESSED, true);
        level.setBlockState(position, pressed, BlockUpdateFlags.DEFAULT);
        updateNeighbours(level, position, pressed);
        level.scheduleUpdate(position, state.getType(), block.requireComponent(BlockComponents.BUTTON_PRESS_DURATION_TICKS));
        playSound(level, position, pressed);
        level.sendGameEvent(player, GameEvents.BLOCK_ACTIVATE, position);
        return UseResult.CONSUME;
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = DefaultBlockHandlers.whenTriggeredByExplosion(block -> USE.execute(block, null, Direction.UP, Vector3f.ZERO, ItemStack.EMPTY));

    public static final TickBlockHandler ON_TICK = (block, random) -> {
        BlockState state = block.getState();
        if (!isPowered(state) || !RedstoneEvents.callBinaryRedstoneChange(block, false)) {
            return;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState released = state.withTrait(BlockTraits.IS_BUTTON_PRESSED, false);
        level.setBlockState(position, released, BlockUpdateFlags.DEFAULT);
        updateNeighbours(level, position, released);
        playSound(level, position, released);
        level.sendGameEvent(null, GameEvents.BLOCK_DEACTIVATE, position);
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (!movedByPiston && isPowered(block.getState())) {
            updateNeighbours(block.getLevel(), block.getPosition(), block.getState());
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) && connectedDirection(block.getState()) == direction ? SignalGetter.MAX_SIGNAL : 0;

    private static void updateNeighbours(Level level, Vector3i position, BlockState state) {
        level.updateNeighborsAt(position, state.getType());
        level.updateNeighborsAt(connectedDirection(state).getOpposite().relative(position), state.getType());
    }

    private static void playSound(Level level, Vector3i position, BlockState state) {
        if (level instanceof CloudLevel cloudLevel) {
            int soundData = BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId();
            cloudLevel.addLevelSoundEvent(position, isPowered(state) ? SoundEvent.BUTTON_CLICK_ON : SoundEvent.BUTTON_CLICK_OFF, soundData);
        }
    }

    private static Direction connectedDirection(BlockState state) {
        return state.ensureTrait(BlockTraits.FACING_DIRECTION);
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_BUTTON_PRESSED);
    }
}
