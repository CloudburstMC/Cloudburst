package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.level.gameevent.GameEventContext;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class FenceGateBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, clickPosition) -> {
        if (player == null) {
            return state;
        }

        Direction facing = player.getHorizontalDirection();
        boolean powered = block.getLevel().hasNeighborSignal(block.getPosition());
        return state
                .withTrait(BlockTraits.CARDINAL_DIRECTION, facing.getCardinalDirection())
                .withTrait(BlockTraits.IS_OPEN, powered)
                .withTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL, powered)
                .withTrait(BlockTraits.IS_IN_WALL, shouldBeLowered(block.getLevel(), block.getPosition(), facing));
    };

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        BlockState state = block.getState();
        boolean nowOpen = !state.ensureTrait(BlockTraits.IS_OPEN);

        if (nowOpen && player != null) {
            CardinalDirection currentCardinal = state.ensureTrait(BlockTraits.CARDINAL_DIRECTION);
            Direction gateFacing = currentCardinal.toDirection();
            if (player.getHorizontalDirection() == gateFacing.getOpposite()) {
                state = state.withTrait(BlockTraits.CARDINAL_DIRECTION, gateFacing.getOpposite().getCardinalDirection());
            }
        }

        state = state.withTrait(BlockTraits.IS_OPEN, nowOpen);
        block.getLevel().setBlockState(block.getPosition(), state, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.IMMEDIATE);
        playSound(block.getLevel(), block.getPosition(), state);
        block.getLevel().sendGameEvent(player, nowOpen ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE, block.getPosition());
        return UseResult.CONSUME;
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = DefaultBlockHandlers.whenTriggeredByExplosion(block -> {
        BlockState state = block.getState();
        if (state.ensureTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL)) {
            return;
        }

        boolean open = !state.ensureTrait(BlockTraits.IS_OPEN);
        BlockState updated = state.withTrait(BlockTraits.IS_OPEN, open);
        Level level = block.getLevel();
        level.setBlockState(block.getPosition(), updated, BlockUpdateFlags.DEFAULT);
        playSound(level, block.getPosition(), updated);
        level.sendGameEvent(open ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE, block.getPosition(), GameEventContext.of(state));
    });

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean signal = level.hasNeighborSignal(position);
        if (signal == state.ensureTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL) || !RedstoneEvents.callBinaryRedstoneChange(level, position, signal)) {
            return;
        }

        BlockState updated = state.withTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL, signal).withTrait(BlockTraits.IS_OPEN, signal);
        level.setBlockState(position, updated, BlockUpdateFlags.CLIENTS);
        if (state.ensureTrait(BlockTraits.IS_OPEN) != signal) {
            playSound(level, position, updated);
            level.sendGameEvent(null, signal ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE, position);
        }
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = block.getState();
        Direction facing = state.ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection();
        if (direction.getAxis() != facing.rotateCounterClockwise().getAxis()) {
            return state;
        }

        return state.withTrait(BlockTraits.IS_IN_WALL, shouldBeLowered(block.getLevel(), block.getPosition(), facing));
    };

    private static void playSound(Level level, Vector3i position, BlockState state) {
        if (level instanceof CloudLevel cloudLevel) {
            int soundData = BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId();
            cloudLevel.addLevelSoundEvent(position, state.ensureTrait(BlockTraits.IS_OPEN) ? SoundEvent.FENCE_GATE_OPEN : SoundEvent.FENCE_GATE_CLOSE, soundData);
        }
    }

    private static boolean shouldBeLowered(Level level, Vector3i position, Direction facing) {
        Direction left = facing.rotateCounterClockwise();
        return level.getBlockState(left.relative(position)).is(BlockTags.WALLS) || level.getBlockState(left.getOpposite().relative(position)).is(BlockTags.WALLS);
    }
}
