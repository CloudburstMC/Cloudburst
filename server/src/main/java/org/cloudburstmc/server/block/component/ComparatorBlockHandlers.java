package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.TickPriority;
import org.cloudburstmc.api.player.Ability;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.ComparatorBlockEntity;
import org.cloudburstmc.server.blockentity.ItemFrameBlockEntity;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.random.RandomGenerator;

@UtilityClass
public class ComparatorBlockHandlers {

    private static final DiodeBehavior BEHAVIOR = new DiodeBehavior() {

        @Override
        public BlockState withPowered(BlockState state, boolean powered) {
            return super.withPowered(state, powered).withTrait(BlockTraits.IS_OUTPUT_LIT, powered);
        }

        @Override
        public int delay(BlockState state) {
            return 2;
        }

        @Override
        public boolean shouldTurnOn(Level level, Vector3i position, BlockState state) {
            int input = this.inputSignal(level, position, state);
            if (input == 0) {
                return false;
            }

            int side = this.alternateSignal(level, position, state);
            return input > side || input == side && !isSubtract(state);
        }

        @Override
        public int inputSignal(Level level, Vector3i position, BlockState state) {
            int signal = super.inputSignal(level, position, state);
            Direction direction = facing(state);
            Block target = level.getBlock(direction.relative(position));
            if (hasAnalogOutput(target)) {
                return analogOutput(target, direction.getOpposite());
            }

            if (signal < SignalGetter.MAX_SIGNAL && level.isRedstoneConductor(target)) {
                Block behind = level.getBlock(direction.relative(target.getPosition()));
                int output = Math.max(itemFrameOutput(level, behind, direction),
                        hasAnalogOutput(behind) ? analogOutput(behind, direction.getOpposite()) : Integer.MIN_VALUE);
                if (output != Integer.MIN_VALUE) {
                    return output;
                }
            }

            return signal;
        }

        @Override
        public void checkTickOnNeighbor(Level level, Vector3i position, BlockState state) {
            if (level.willUpdateThisTick(position, state.getType())) {
                return;
            }

            int output = calculateOutputSignal(level, position, state);
            if (output != storedOutput(level, position) || this.isPowered(state) != this.shouldTurnOn(level, position, state)) {
                TickPriority priority = this.shouldPrioritize(level, position, state) ? TickPriority.HIGH : TickPriority.NORMAL;
                level.scheduleUpdate(position, state.getType(), 2, priority);
            }
        }

        @Override
        public void tick(Block block, RandomGenerator random) {
            refreshOutputState(block.getLevel(), block.getPosition(), block.getState());
        }

        @Override
        public int outputSignal(Block block) {
            return storedOutput(block.getLevel(), block.getPosition());
        }
    };

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            BEHAVIOR.placementState(state, player);

    public static final PlaceBlockHandler ON_PLACE = BEHAVIOR::place;

    public static final SurviveBlockHandler CAN_SURVIVE = BEHAVIOR::canSurvive;

    public static final ShapeUpdateHandler UPDATE_SHAPE = BEHAVIOR::updateShape;

    public static final UseBlockHandler USE = (block, player, face, _, item) -> {
        if (!player.getAbilities().get(Ability.BUILD)) {
            return UseResult.PASS;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        state = state.withTrait(BlockTraits.IS_OUTPUT_SUBTRACT, !isSubtract(state));
        level.setBlockState(position, state, BlockUpdateFlags.CLIENTS);
        if (CloudBlockRegistry.get().sameBlock(level.getBlockState(position).getType(), state.getType())) {
            refreshOutputState(level, position, state);
        }

        return UseResult.CONSUME;
    };

    public static final TickBlockHandler ON_TICK = BEHAVIOR::tick;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = BEHAVIOR::neighborChanged;

    public static final BlockAddedHandler ON_ADDED = BEHAVIOR::onAdded;

    public static final BlockRemovedHandler ON_REMOVE = BEHAVIOR::onRemove;

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = BEHAVIOR::signal;

    private static int calculateOutputSignal(Level level, Vector3i position, BlockState state) {
        int input = BEHAVIOR.inputSignal(level, position, state);
        if (input == 0) {
            return 0;
        }

        int side = BEHAVIOR.alternateSignal(level, position, state);
        if (side > input) {
            return 0;
        }

        return isSubtract(state) ? input - side : input;
    }

    private static void refreshOutputState(Level level, Vector3i position, BlockState state) {
        int output = calculateOutputSignal(level, position, state);
        ComparatorBlockEntity comparator = blockEntity(level, position);
        int oldOutput = 0;
        if (comparator != null) {
            oldOutput = comparator.getOutputSignal();
            comparator.setOutputSignal(output);
            comparator.setDirty();
        }

        if (oldOutput == output && isSubtract(state)) {
            return;
        }

        boolean sourceOn = BEHAVIOR.shouldTurnOn(level, position, state);
        boolean on = BEHAVIOR.isPowered(state);
        if (on && !sourceOn) {
            if (!RedstoneEvents.callBinaryRedstoneChange(level, position, false)) {
                return;
            }

            level.setBlockState(position, BEHAVIOR.withPowered(state, false), BlockUpdateFlags.CLIENTS);
        } else if (!on && sourceOn) {
            if (!RedstoneEvents.callBinaryRedstoneChange(level, position, true)) {
                return;
            }

            level.setBlockState(position, BEHAVIOR.withPowered(state, true), BlockUpdateFlags.CLIENTS);
        }

        BEHAVIOR.updateNeighborsInFront(level, position, state);
    }

    private static int storedOutput(Level level, Vector3i position) {
        ComparatorBlockEntity comparator = blockEntity(level, position);
        return comparator == null ? 0 : comparator.getOutputSignal();
    }

    private static @Nullable ComparatorBlockEntity blockEntity(Level level, Vector3i position) {
        return level.getBlockEntity(position) instanceof ComparatorBlockEntity comparator ? comparator : null;
    }

    private static int itemFrameOutput(Level level, Block block, Direction facing) {
        BlockState state = block.getState();
        if (state.getType() != BlockTypes.FRAME && state.getType() != BlockTypes.GLOW_FRAME
                || state.ensureTrait(BlockTraits.FACING_DIRECTION) != facing
                || !(level.getBlockEntity(block.getPosition()) instanceof ItemFrameBlockEntity frame)) {
            return Integer.MIN_VALUE;
        }

        return frame.getItem().isEmpty() ? 0 : frame.getItemRotation() % 8 + 1;
    }

    private static boolean hasAnalogOutput(Block block) {
        return block.requireComponent(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL).execute(block.getState());
    }

    private static int analogOutput(Block block, Direction direction) {
        return block.requireComponent(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL).execute(block, direction);
    }

    private static boolean isSubtract(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_OUTPUT_SUBTRACT);
    }
}
