package org.cloudburstmc.server.block.component;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.api.item.ItemStack;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.LeverDirection;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class LeverBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) -> {
        Direction alignment = player == null ? Direction.NORTH : player.getHorizontalDirection();
        return state.withTrait(BlockTraits.LEVER_DIRECTION, LeverDirection.forDirection(face, alignment));
    };

    public static final SurviveBlockHandler CAN_SURVIVE = block ->
            PlacementSupport.hasFullFaceSupport(block.getLevel(), block.getPosition(), connectedDirection(block.getState()));

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) ->
            direction == connectedDirection(block.getState()).getOpposite() && !CAN_SURVIVE.execute(block)
                    ? BlockStates.AIR : block.getState();

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        if (!RedstoneEvents.callBinaryRedstoneChange(block, !isPowered(block.getState()))) {
            return UseResult.CONSUME;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState pulled = block.getState().withTrait(BlockTraits.IS_OPEN, !isPowered(block.getState()));
        level.setBlockState(position, pulled, BlockUpdateFlags.DEFAULT);
        updateNeighbours(level, position, pulled);
        if (level instanceof CloudLevel cloudLevel) {
            cloudLevel.addLevelSoundEvent(position, isPowered(pulled) ? SoundEvent.POWER_ON : SoundEvent.POWER_OFF);
        }
        level.sendGameEvent(player, isPowered(pulled) ? GameEvents.BLOCK_ACTIVATE : GameEvents.BLOCK_DEACTIVATE, position);

        return UseResult.CONSUME;
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = DefaultBlockHandlers.whenTriggeredByExplosion(block -> USE.execute(block, null, Direction.UP, Vector3f.ZERO, ItemStack.EMPTY));

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (!movedByPiston && isPowered(block.getState())) {
            updateNeighbours(block.getLevel(), block.getPosition(), block.getState());
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) -> isPowered(block.getState()) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) -> isPowered(block.getState()) && connectedDirection(block.getState()) == direction ? SignalGetter.MAX_SIGNAL : 0;

    private static void updateNeighbours(Level level, Vector3i position, BlockState state) {
        level.updateNeighborsAt(position, state.getType());
        level.updateNeighborsAt(connectedDirection(state).getOpposite().relative(position), state.getType());
    }

    private static Direction connectedDirection(BlockState state) {
        return state.ensureTrait(BlockTraits.LEVER_DIRECTION).getDirection();
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_OPEN);
    }
}
