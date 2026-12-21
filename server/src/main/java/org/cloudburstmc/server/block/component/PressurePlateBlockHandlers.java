package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.block.util.PressurePlate;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class PressurePlateBlockHandlers {

    private static final float TOUCH_INSET = 1 / 16f;
    private static final float TOUCH_HEIGHT = 4 / 16f;

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        Vector3i below = Direction.DOWN.relative(block.getPosition());
        return BlockSupport.canSupportRigidBlock(block.getLevel(), below)
                || BlockSupport.canSupportCenter(block.getLevel(), below, Direction.UP);
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) ->
            direction == Direction.DOWN && !CAN_SURVIVE.execute(block) ? BlockStates.AIR : block.getState();

    public static EntityInsideBlockHandler entityInside(PressurePlate plate) {
        return (block, entity, precise) -> {
            int signal = signal(block.getState());
            if (signal == 0) {
                checkPressed(plate, entity, block.getLevel(), block.getPosition(), block.getState(), signal);
            }
        };
    }

    public static TickBlockHandler tick(PressurePlate plate) {
        return (block, random) -> {
            int signal = signal(block.getState());
            if (signal > 0) {
                checkPressed(plate, null, block.getLevel(), block.getPosition(), block.getState(), signal);
            }
        };
    }

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (!movedByPiston && signal(block.getState()) > 0) {
            updateNeighbours(block.getLevel(), block.getPosition(), block.getState());
        }
    };

    private static void checkPressed(PressurePlate plate, @Nullable Entity sourceEntity, Level level, Vector3i position, BlockState state, int oldSignal) {
        int signal = plate.signalStrength(level.getNearbyEntities(touchBounds(position), plate::senses).size());
        boolean wasPressed = oldSignal > 0;
        boolean isPressed = signal > 0;
        if (oldSignal != signal) {
            signal = RedstoneEvents.callRedstoneChange(level, position, oldSignal, signal).getNewCurrent();
            isPressed = signal > 0;
        }

        if (oldSignal != signal) {
            BlockState updated = state.withTrait(BlockTraits.REDSTONE_SIGNAL, signal);
            level.setBlockState(position, updated, BlockUpdateFlags.CLIENTS);
            updateNeighbours(level, position, updated);
        }

        if (!isPressed && wasPressed) {
            playSound(level, position, state, SoundEvent.PRESSURE_PLATE_CLICK_OFF);
            level.sendGameEvent(sourceEntity, GameEvents.BLOCK_DEACTIVATE, position);
        } else if (isPressed && !wasPressed) {
            playSound(level, position, state, SoundEvent.PRESSURE_PLATE_CLICK_ON);
            level.sendGameEvent(sourceEntity, GameEvents.BLOCK_ACTIVATE, position);
        }

        if (isPressed) {
            level.scheduleUpdate(position, state.getType(), plate.pressedTicks());
        }
    }

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) -> signal(block.getState());

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            direction == Direction.UP ? signal(block.getState()) : 0;

    private static void updateNeighbours(Level level, Vector3i position, BlockState state) {
        level.updateNeighborsAt(position, state.getType());
        level.updateNeighborsAt(Direction.DOWN.relative(position), state.getType());
    }

    private static void playSound(Level level, Vector3i position, BlockState state, SoundEvent sound) {
        if (level instanceof CloudLevel cloudLevel) {
            cloudLevel.addLevelSoundEvent(position, sound, BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId());
        }
    }

    private static BoundingBox touchBounds(Vector3i position) {
        return new BoundingBox(position.getX() + TOUCH_INSET, position.getY(), position.getZ() + TOUCH_INSET,
                position.getX() + 1 - TOUCH_INSET, position.getY() + TOUCH_HEIGHT, position.getZ() + 1 - TOUCH_INSET);
    }

    private static int signal(BlockState state) {
        return state.ensureTrait(BlockTraits.REDSTONE_SIGNAL);
    }
}
