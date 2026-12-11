package org.cloudburstmc.server.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.AnalogOutputHandler;
import org.cloudburstmc.api.block.component.BlockAddedHandler;
import org.cloudburstmc.api.block.component.BlockRemovedHandler;
import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.hostile.Warden;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.SculkSensorBlockEntity;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.random.RandomGenerator;

public record SculkSensorHandlers(int activeTicks, int listenerRadius, boolean calibrated) {

    public static final ComponentType<SculkSensorHandlers> COMPONENT = ComponentType.of("cloudburst:sculk_sensor_behavior", SculkSensorHandlers.class);

    public static final int INACTIVE = 0;
    public static final int ACTIVE = 1;
    public static final int COOLDOWN = 2;
    public static final int COOLDOWN_TICKS = 10;

    private static final float[] RESONANCE_PITCH_BEND = resonancePitchBend();

    public static final BlockAddedHandler ON_ADDED = (block, oldState, _) -> {
        if (CloudBlockRegistry.get().sameBlock(oldState.getType(), block.getState().getType())) {
            return;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        SculkSensorBlockEntity sensor = sensor(level, position);
        if (sensor != null && sensor.getPower() > 0 && !level.isUpdateScheduled(position, block.getState().getType())) {
            sensor.setPower(0);
        }
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, _) -> {
        if (phase(block.getState()) == ACTIVE) {
            updateNeighbours(block.getLevel(), block.getPosition(), block.getState().getType());
        }
    };

    public static final AnalogOutputHandler GET_ANALOG_OUTPUT_SIGNAL = (block, _) -> {
        SculkSensorBlockEntity sensor = sensor(block.getLevel(), block.getPosition());
        return sensor != null && phase(block.getState()) == ACTIVE ? sensor.getLastVibrationFrequency() : 0;
    };

    public static int phase(BlockState state) {
        return state.ensureTrait(BlockTraits.SCULK_SENSOR_PHASE);
    }

    public static boolean canActivate(BlockState state) {
        return phase(state) == INACTIVE;
    }

    public static Direction facing(BlockState state) {
        return state.ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection();
    }

    public BlockState placementState(BlockState state, @Nullable Player player) {
        if (!this.calibrated || player == null) {
            return state;
        }

        return state.withTrait(BlockTraits.CARDINAL_DIRECTION, player.getHorizontalDirection().getCardinalDirection());
    }

    public void tick(Block block, RandomGenerator random) {
        BlockState state = block.getState();
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        if (phase(state) == ACTIVE) {
            deactivate(level, position, state);
        } else if (phase(state) == COOLDOWN) {
            level.setBlockState(position, state.withTrait(BlockTraits.SCULK_SENSOR_PHASE, INACTIVE), BlockUpdateFlags.DEFAULT);
            playSoundUnlessWaterlogged(level, position, SoundTypes.POWER_OFF_SCULK_SENSOR, random);
        }
    }

    public void stepOn(Block block, Entity entity) {
        BlockState state = block.getState();
        if (!canActivate(state) || entity instanceof Warden || !(block.getLevel() instanceof CloudLevel level)) {
            return;
        }

        SculkSensorBlockEntity sensor = sensor(level, block.getPosition());
        if (sensor != null && sensor.getVibrationUser().canReceiveVibration(level, block.getPosition(), GameEvents.STEP, GameEventContext.of(state))) {
            sensor.getListener()
                    .forceScheduleVibration(level, GameEvents.STEP, GameEventContext.of(entity), entity.getPosition());
        }
    }

    public void activate(@Nullable Entity sourceEntity, CloudLevel level, Vector3i position, BlockState state, int power, int frequency) {
        SculkSensorBlockEntity sensor = sensor(level, position);
        int previous = sensor != null ? sensor.getPower() : 0;
        power = RedstoneEvents.callRedstoneChange(level, position, previous, power).getNewCurrent();
        if (power == 0) {
            return;
        }

        if (sensor != null) {
            sensor.setPower(power);
        }

        level.setBlockState(position, state.withTrait(BlockTraits.SCULK_SENSOR_PHASE, ACTIVE), BlockUpdateFlags.DEFAULT);
        level.scheduleUpdate(position, state.getType(), this.activeTicks);
        updateNeighbours(level, position, state.getType());
        tryResonateVibration(sourceEntity, level, position, frequency);
        level.sendGameEvent(sourceEntity, GameEvents.SCULK_SENSOR_TENDRILS_CLICKING, position);
        playSoundUnlessWaterlogged(level, position, SoundTypes.POWER_ON_SCULK_SENSOR, level.getRandom());
    }

    private static void deactivate(Level level, Vector3i position, BlockState state) {
        SculkSensorBlockEntity sensor = sensor(level, position);
        int previous = sensor != null ? sensor.getPower() : 0;
        int current = RedstoneEvents.callRedstoneChange(level, position, previous, 0).getNewCurrent();
        if (current > 0) {
            if (sensor != null) {
                sensor.setPower(current);
            }

            updateNeighbours(level, position, state.getType());
            return;
        }

        if (sensor != null) {
            sensor.setPower(0);
        }

        level.setBlockState(position, state.withTrait(BlockTraits.SCULK_SENSOR_PHASE, COOLDOWN), BlockUpdateFlags.DEFAULT);
        level.scheduleUpdate(position, state.getType(), COOLDOWN_TICKS);
        updateNeighbours(level, position, state.getType());
    }

    private static void tryResonateVibration(@Nullable Entity sourceEntity, Level level, Vector3i position, int frequency) {
        for (Direction direction : Direction.values()) {
            Vector3i neighbor = direction.relative(position);
            BlockState neighborState = level.getBlockState(neighbor);
            if (neighborState.is(BlockTags.VIBRATION_RESONATORS)) {
                level.sendGameEvent(GameEvents.resonance(frequency), neighbor, GameEventContext.of(sourceEntity, neighborState));
                level.playSound(neighbor, SoundTypes.RESONATE_AMETHYST_BLOCK, 1, RESONANCE_PITCH_BEND[frequency]);
            }
        }
    }

    private static void updateNeighbours(Level level, Vector3i position, BlockType source) {
        level.updateNeighborsAt(position, source);
        level.updateNeighborsAt(Direction.DOWN.relative(position), source);
    }

    public int signal(Block block, Direction direction) {
        if (this.calibrated && direction == facing(block.getState())) {
            return 0;
        }

        return power(block);
    }

    public int directSignal(Block block, Direction direction) {
        return direction == Direction.UP ? this.signal(block, direction) : 0;
    }

    public int backSignal(Level level, Vector3i position, BlockState state) {
        Direction direction = facing(state).getOpposite();
        return level.getSignal(direction.relative(position), direction);
    }

    private static int power(Block block) {
        SculkSensorBlockEntity sensor = sensor(block.getLevel(), block.getPosition());
        return sensor == null ? 0 : sensor.getPower();
    }

    private static @Nullable SculkSensorBlockEntity sensor(Level level, Vector3i position) {
        return level.getBlockEntity(position) instanceof SculkSensorBlockEntity sensor ? sensor : null;
    }

    private static void playSoundUnlessWaterlogged(Level level, Vector3i position, SoundType sound, RandomGenerator random) {
        LiquidState liquid = level.getBlock(position).getLiquid();
        if (liquid.isSource() && liquid.getType().isSameFamily(LiquidTypes.WATER)) {
            return;
        }

        level.playSound(position, sound, 1, random.nextFloat() * 0.2f + 0.8f);
    }

    private static float[] resonancePitchBend() {
        int[] tones = {0, 0, 2, 4, 6, 7, 9, 10, 12, 14, 15, 18, 19, 21, 22, 24};
        float[] pitches = new float[tones.length];
        for (int i = 0; i < tones.length; i++) {
            pitches[i] = (float) Math.pow(2, (tones[i] - 12) / 12.0);
        }

        return pitches;
    }
}
