package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.block.component.BlockExplosionHandler;
import org.cloudburstmc.api.block.BlockTypes;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;

import java.util.List;

@UtilityClass
public class DoorBlockHandlers {

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        if (!isUpper(block.getState())) {
            return PlacementSupport.hasFloorSupport(block.getLevel(), block.getPosition());
        }

        return block.getRelativeState(0, -1, 0).getType() == block.getState().getType();
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = block.getState();
        boolean upper = isUpper(state);
        if (direction.getAxis() != Direction.Axis.Y || upper == (direction == Direction.UP)) {
            return !upper && direction == Direction.DOWN && !CAN_SURVIVE.execute(block) ? BlockStates.AIR : state;
        }

        BlockState neighborState = neighbor.getState();
        return isDoor(neighborState) && isUpper(neighborState) != upper ? neighborState.withTrait(BlockTraits.IS_UPPER_BLOCK, upper) : BlockStates.AIR;
    };

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        BlockState opened = block.getState().withTrait(BlockTraits.IS_OPEN, !isOpen(block.getState()));
        block.getLevel().setBlockState(block.getPosition(), opened, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.IMMEDIATE);
        playSound(block.getLevel(), block.getPosition(), opened);
        block.getLevel().sendGameEvent(player, isOpen(opened) ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE, block.getPosition());
        return UseResult.CONSUME;
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = DefaultBlockHandlers.whenTriggeredByExplosion(block -> {
        BlockState state = block.getState();
        if (block.requireComponent(BlockComponents.CAN_OPEN_BY_WIND_CHARGE) && !state.ensureTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL) && !state.ensureTrait(BlockTraits.IS_UPPER_BLOCK)) {
            USE.execute(block, null, Direction.UP, Vector3f.ZERO, ItemStack.EMPTY);
        }
    });

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> {
        BlockState state = block.getState();
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        Vector3i other = (isUpper(state) ? Direction.DOWN : Direction.UP).relative(position);
        boolean signal = level.hasNeighborSignal(position) || level.hasNeighborSignal(other);
        if (source == state.getType() || signal == state.ensureTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL)
                || !RedstoneEvents.callBinaryRedstoneChange(level, position, signal)) {
            return;
        }

        BlockState updated = state.withTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL, signal).withTrait(BlockTraits.IS_OPEN, signal);
        if (signal != isOpen(state)) {
            playSound(level, position, updated);
            level.sendGameEvent(null, signal ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE, position);
        }

        level.setBlockState(position, updated, BlockUpdateFlags.CLIENTS);
    };

    public static final BlockLootHandler GET_LOOT = (block, context) ->
            isUpper(block.getState()) ? List.of() : DefaultBlockHandlers.GET_LOOT.execute(block, context);

    public static final BlockDestroyHandler ON_DESTROY = (block, context) -> {
        BlockState state = block.getState();
        if (isUpper(state) && context.entity() instanceof Player player && player.isCreative()) {
            removeLowerWithoutDrops(block);
        }

        DefaultBlockHandlers.ON_DESTROY.execute(block, context);
    };

    static boolean isDoor(BlockState state) {
        return state.getType().is(BlockTags.DOOR);
    }

    private static void removeLowerWithoutDrops(Block block) {
        Level level = block.getLevel();
        Vector3i below = Direction.DOWN.relative(block.getPosition());
        BlockState belowState = level.getBlockState(below);
        if (belowState.getType() != block.getState().getType() || isUpper(belowState)) {
            return;
        }

        level.setBlockState(below, BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.SUPPRESS_DROPS);
        if (level instanceof CloudLevel cloudLevel) {
            Vector3f center = below.toFloat().add(0.5f, 0.5f, 0.5f);
            cloudLevel.addChunkPacket(center, LevelEffectPacketFactory.blockDestruction(center, belowState, true));
        }
    }

    private static boolean isUpper(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_UPPER_BLOCK);
    }

    private static boolean isOpen(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_OPEN);
    }

    private static void playSound(Level level, Vector3i position, BlockState state) {
        if (level instanceof CloudLevel cloudLevel) {
            int soundData = BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId();
            cloudLevel.addLevelSoundEvent(position, isOpen(state) ? SoundEvent.DOOR_OPEN : SoundEvent.DOOR_CLOSE, soundData);
        }
    }
}
