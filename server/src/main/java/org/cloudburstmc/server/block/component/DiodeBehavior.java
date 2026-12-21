package org.cloudburstmc.server.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.PlaceBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.TickPriority;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockVariants;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.random.RandomGenerator;

public abstract class DiodeBehavior {

    private static final PlaceBlockHandler DEFAULT_PLACE = new DefaultBlockPlaceHandler();

    public boolean isPowered(BlockState state) {
        return variants(state).isOn(state);
    }

    public BlockState withPowered(BlockState state, boolean powered) {
        return variants(state).with(state, powered);
    }

    public abstract int delay(BlockState state);

    public static Direction facing(BlockState state) {
        return state.ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection();
    }

    public BlockState placementState(BlockState state, Player player) {
        return player == null ? state
                : state.withTrait(BlockTraits.CARDINAL_DIRECTION, player.getHorizontalDirection().getOpposite().getCardinalDirection());
    }

    public boolean place(BlockState state, Block block, @Nullable Player player, Direction face, Vector3f click) {
        if (!DEFAULT_PLACE.execute(state, block, player, face, click)) {
            return false;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        if (this.shouldTurnOn(level, position, state)) {
            level.scheduleUpdate(position, state.getType(), 1);
        }

        return true;
    }

    public boolean canSurvive(Block block) {
        return BlockSupport.canSupportRigidBlock(block.getLevel(), Direction.DOWN.relative(block.getPosition()));
    }

    public BlockState updateShape(Block block, Direction direction, Block neighbor) {
        if (direction == Direction.DOWN && !BlockSupport.canSupportRigidBlock(block.getLevel(), neighbor.getPosition())) {
            return BlockStates.AIR;
        }

        return block.getState();
    }

    public void tick(Block block, RandomGenerator random) {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        if (this.isLocked(level, position, state)) {
            return;
        }

        boolean on = this.isPowered(state);
        boolean shouldTurnOn = this.shouldTurnOn(level, position, state);
        if (on && !shouldTurnOn) {
            if (!RedstoneEvents.callBinaryRedstoneChange(block, false)) {
                return;
            }

            level.setBlockState(position, this.withPowered(state, false), BlockUpdateFlags.CLIENTS);
        } else if (!on) {
            if (!RedstoneEvents.callBinaryRedstoneChange(block, true)) {
                return;
            }

            level.setBlockState(position, this.withPowered(state, true), BlockUpdateFlags.CLIENTS);
            if (!shouldTurnOn) {
                level.scheduleUpdate(position, state.getType(), this.delay(state), TickPriority.VERY_HIGH);
            }
        }
    }

    public void neighborChanged(Block block, BlockType source, boolean movedByPiston) {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        if (this.canSurvive(block)) {
            this.checkTickOnNeighbor(level, position, block.getState());
            return;
        }

        level.breakBlock(position, null, null, false);
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(direction.relative(position), block.getState().getType());
        }
    }

    public void checkTickOnNeighbor(Level level, Vector3i position, BlockState state) {
        if (this.isLocked(level, position, state)) {
            return;
        }

        boolean on = this.isPowered(state);
        if (on == this.shouldTurnOn(level, position, state) || level.willUpdateThisTick(position, state.getType())) {
            return;
        }

        TickPriority priority = TickPriority.HIGH;
        if (this.shouldPrioritize(level, position, state)) {
            priority = TickPriority.EXTREMELY_HIGH;
        } else if (on) {
            priority = TickPriority.VERY_HIGH;
        }

        level.scheduleUpdate(position, state.getType(), this.delay(state), priority);
    }

    public boolean shouldPrioritize(Level level, Vector3i position, BlockState state) {
        Direction output = facing(state).getOpposite();
        BlockState front = level.getBlockState(output.relative(position));
        return CloudBlockRegistry.get().requireComponent(front.getType(), BlockComponents.IS_DIODE) && facing(front) != output;
    }

    public void onAdded(Block block, BlockState oldState, boolean movedByPiston) {
        this.updateNeighborsInFront(block.getLevel(), block.getPosition(), block.getState());
    }

    public void onRemove(Block block, boolean movedByPiston) {
        if (!movedByPiston) {
            this.updateNeighborsInFront(block.getLevel(), block.getPosition(), block.getState());
        }
    }

    public void updateNeighborsInFront(Level level, Vector3i position, BlockState state) {
        Direction direction = facing(state);
        Vector3i front = direction.getOpposite().relative(position);
        level.neighborChanged(front, state.getType());
        level.updateNeighborsAtExceptFromFacing(front, state.getType(), direction);
    }

    public boolean isLocked(Level level, Vector3i position, BlockState state) {
        return false;
    }

    public boolean sideInputDiodesOnly() {
        return false;
    }

    public boolean shouldTurnOn(Level level, Vector3i position, BlockState state) {
        return this.inputSignal(level, position, state) > 0;
    }

    public int inputSignal(Level level, Vector3i position, BlockState state) {
        Direction direction = facing(state);
        Vector3i input = direction.relative(position);
        int signal = level.getSignal(input, direction);
        if (signal >= SignalGetter.MAX_SIGNAL) {
            return signal;
        }

        BlockState inputState = level.getBlockState(input);
        return inputState.getTraits().containsKey(BlockTraits.REDSTONE_SIGNAL) ? Math.max(signal, inputState.ensureTrait(BlockTraits.REDSTONE_SIGNAL)) : signal;
    }

    public int alternateSignal(Level level, Vector3i position, BlockState state) {
        Direction direction = facing(state);
        Direction clockwise = direction.rotateClockwise();
        Direction counterClockwise = direction.rotateCounterClockwise();
        return Math.max(
                level.getControlInputSignal(clockwise.relative(position), clockwise, this.sideInputDiodesOnly()),
                level.getControlInputSignal(counterClockwise.relative(position), counterClockwise, this.sideInputDiodesOnly())
        );
    }

    public int outputSignal(Block block) {
        return SignalGetter.MAX_SIGNAL;
    }

    public int signal(Block block, Direction direction) {
        BlockState state = block.getState();
        return facing(state) == direction && this.isPowered(state) ? this.outputSignal(block) : 0;
    }

    private static BlockVariants variants(BlockState state) {
        return CloudBlockRegistry.get().requireVariants(state.getType());
    }
}
