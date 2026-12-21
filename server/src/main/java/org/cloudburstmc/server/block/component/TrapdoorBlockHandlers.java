package org.cloudburstmc.server.block.component;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.block.component.BlockExplosionHandler;
import org.cloudburstmc.api.block.BlockComponents;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class TrapdoorBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, clickPosition) -> {
        BlockState placementState = DefaultPlacementStateHandler.INSTANCE.execute(state, block, player, face, clickPosition);
        boolean upsideDown = face == Direction.DOWN || face != Direction.UP && clickPosition.getY() > 0.5f;
        boolean powered = block.getLevel().hasNeighborSignal(block.getPosition());
        return placementState.withTrait(BlockTraits.IS_UPSIDE_DOWN, upsideDown)
                .withTrait(BlockTraits.IS_OPEN, powered)
                .withTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL, powered);
    };

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        BlockState toggled = block.getState().withTrait(BlockTraits.IS_OPEN, !block.getState().ensureTrait(BlockTraits.IS_OPEN));
        block.getLevel().setBlockState(block.getPosition(), toggled, BlockUpdateFlags.CLIENTS);
        playSound(block.getLevel(), block.getPosition(), toggled);
        block.getLevel().sendGameEvent(player, toggled.ensureTrait(BlockTraits.IS_OPEN) ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE,
                block.getPosition());
        return UseResult.CONSUME;
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = DefaultBlockHandlers.whenTriggeredByExplosion(block -> {
        BlockState state = block.getState();
        if (block.requireComponent(BlockComponents.CAN_OPEN_BY_WIND_CHARGE) && !state.ensureTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL)) {
            USE.execute(block, null, Direction.UP, Vector3f.ZERO, ItemStack.EMPTY);
        }
    });

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean signal = level.hasNeighborSignal(position);
        if (signal == state.ensureTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL) || !RedstoneEvents.callBinaryRedstoneChange(block, signal)) {
            return;
        }

        if (state.ensureTrait(BlockTraits.IS_OPEN) != signal) {
            state = state.withTrait(BlockTraits.IS_OPEN, signal);
            playSound(level, position, state);
            level.sendGameEvent(null, signal ? GameEvents.BLOCK_OPEN : GameEvents.BLOCK_CLOSE, position);
        }

        level.setBlockState(position, state.withTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL, signal), BlockUpdateFlags.CLIENTS);
    };

    private static void playSound(Level level, Vector3i position, BlockState state) {
        if (level instanceof CloudLevel cloudLevel) {
            int soundData = BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId();
            cloudLevel.addLevelSoundEvent(position, state.ensureTrait(BlockTraits.IS_OPEN) ? SoundEvent.TRAPDOOR_OPEN : SoundEvent.TRAPDOOR_CLOSE, soundData);
        }
    }
}
