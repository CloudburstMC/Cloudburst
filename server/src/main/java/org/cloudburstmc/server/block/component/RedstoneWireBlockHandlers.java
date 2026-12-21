package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.block.trait.EnumBlockTrait;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Ability;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.RedstoneSide;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.HashSet;
import java.util.Set;

@UtilityClass
public class RedstoneWireBlockHandlers {

    private static final ThreadLocal<SignalState> SIGNAL_STATE = ThreadLocal.withInitial(SignalState::new);

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, _, _, _) ->
            connectionState(block.getLevel(), block.getPosition(), withAllSides(state, RedstoneSide.SIDE));

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        Vector3i below = Direction.DOWN.relative(block.getPosition());
        return canSurviveOn(block.getLevel(), below, block.getLevel().getBlockState(below));
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        if (direction == Direction.DOWN) {
            return canSurviveOn(level, neighbor.getPosition(), neighbor.getState()) ? state : BlockStates.AIR;
        }

        if (direction == Direction.UP) {
            return connectionState(level, position, state);
        }

        RedstoneSide side = connectingSide(level, position, direction);
        if (side.isConnected() == state.ensureTrait(sideTrait(direction)).isConnected() && !isCross(state)) {
            return state.withTrait(sideTrait(direction), side);
        }

        BlockState cross = withAllSides(state, RedstoneSide.SIDE).withTrait(sideTrait(direction), side);
        return connectionState(level, position, cross);
    };

    public static final IndirectShapeUpdateHandler UPDATE_INDIRECT_NEIGHBOUR_SHAPES = (block, flags, limit) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vector3i side = direction.relative(position);
            if (state.ensureTrait(sideTrait(direction)) == RedstoneSide.NONE || level.getBlockState(side).getType() == state.getType()) {
                continue;
            }

            for (Direction vertical : new Direction[]{Direction.DOWN, Direction.UP}) {
                Vector3i wire = vertical.relative(side);
                if (level.getBlockState(wire).getType() == state.getType()) {
                    Vector3i neighbor = direction.getOpposite().relative(wire);
                    level.neighborShapeChanged(direction.getOpposite(), wire, neighbor, level.getBlockState(neighbor), flags, limit);
                }
            }
        }
    };

    public static final UseBlockHandler USE = (block, player, _, _, _) -> {
        if (player == null || !player.getAbilities().get(Ability.BUILD)) {
            return UseResult.PASS;
        }

        BlockState state = block.getState();
        if (!isCross(state) && !isDot(state)) {
            return UseResult.PASS;
        }

        BlockState toggled = withAllSides(state, isCross(state) ? RedstoneSide.NONE : RedstoneSide.SIDE);
        BlockState updated = connectionState(block.getLevel(), block.getPosition(), toggled);
        if (updated == state) {
            return UseResult.PASS;
        }

        block.getLevel().setBlockState(block.getPosition(), updated, BlockUpdateFlags.DEFAULT);
        updateOnShapeChange(block.getLevel(), block.getPosition(), state, updated);
        return UseResult.CONSUME;
    };

    public static final ComplexBlockHandler ON_PLACED = block -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        updatePowerStrength(level, position, state);
        for (Direction direction : Direction.Plane.VERTICAL) {
            level.updateNeighborsAt(direction.relative(position), state.getType());
        }

        updateNeighborsOfNeighboringWires(level, position, state.getType());
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (movedByPiston) {
            return;
        }

        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(direction.relative(position), state.getType());
        }

        updatePowerStrength(level, position, state);
        updateNeighborsOfNeighboringWires(level, position, state.getType());
    };

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, _, _) -> {
        if (CAN_SURVIVE.execute(block)) {
            updatePowerStrength(block.getLevel(), block.getPosition(), block.getState());
        } else {
            block.getLevel().breakBlock(block.getPosition(), null, null, false);
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = _ -> SIGNAL_STATE.get().emits;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) -> {
        if (!SIGNAL_STATE.get().emits || direction == Direction.DOWN) {
            return 0;
        }

        BlockState state = block.getState();
        int power = state.ensureTrait(BlockTraits.REDSTONE_SIGNAL);
        if (power == 0) {
            return 0;
        }

        if (direction != Direction.UP) {
            BlockState connected = connectionState(block.getLevel(), block.getPosition(), state);
            if (!connected.ensureTrait(sideTrait(direction.getOpposite())).isConnected()) {
                return 0;
            }
        }

        return power;
    };

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            SIGNAL_STATE.get().emits ? GET_REDSTONE_SIGNAL.execute(block, direction) : 0;

    public static final RedstoneSignalHandler GET_CONTROL_INPUT_SIGNAL = (block, _) ->
            block.getState().ensureTrait(BlockTraits.REDSTONE_SIGNAL);

    public static final RedstoneConnectionHandler CONNECTS_TO_REDSTONE_WIRE = (_, _) -> true;

    public static int getBlockSignal(Level level, Vector3i position) {
        SignalState signalState = SIGNAL_STATE.get();
        signalState.emits = false;
        try {
            return level.getBestNeighborSignal(position);
        } finally {
            signalState.emits = true;
        }
    }

    public static EnumBlockTrait<RedstoneSide> sideTrait(Direction direction) {
        return switch (direction) {
            case NORTH -> BlockTraits.REDSTONE_NORTH;
            case EAST -> BlockTraits.REDSTONE_EAST;
            case SOUTH -> BlockTraits.REDSTONE_SOUTH;
            case WEST -> BlockTraits.REDSTONE_WEST;
            default -> throw new IllegalArgumentException("Not horizontal: " + direction);
        };
    }

    private static void updatePowerStrength(Level level, Vector3i position, BlockState state) {
        int target = targetStrength(level, position, state.getType());
        int previous = state.ensureTrait(BlockTraits.REDSTONE_SIGNAL);
        if (previous != target && level.getBlockState(position) == state) {
            target = RedstoneEvents.callRedstoneChange(level, position, previous, target).getNewCurrent();
        }

        if (previous == target) {
            return;
        }

        if (level.getBlockState(position) == state) {
            level.setBlockState(position, state.withTrait(BlockTraits.REDSTONE_SIGNAL, target), BlockUpdateFlags.CLIENTS);
        }

        Set<HashedPosition> toUpdate = new HashSet<>();
        toUpdate.add(new HashedPosition(position));
        for (Direction direction : Direction.values()) {
            toUpdate.add(new HashedPosition(direction.relative(position)));
        }

        for (HashedPosition update : toUpdate) {
            level.updateNeighborsAt(update.position(), state.getType());
        }
    }

    private static int targetStrength(Level level, Vector3i position, BlockType wire) {
        int blockSignal = getBlockSignal(level, position);
        return blockSignal == 15 ? blockSignal : Math.max(blockSignal, incomingWireSignal(level, position, wire));
    }

    private static int incomingWireSignal(Level level, Vector3i position, BlockType wire) {
        int signal = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vector3i neighbor = direction.relative(position);
            signal = Math.max(signal, wireSignal(level, neighbor, wire));
            boolean neighborConducts = conducts(level, neighbor);
            if (neighborConducts && !conducts(level, Direction.UP.relative(position))) {
                signal = Math.max(signal, wireSignal(level, Direction.UP.relative(neighbor), wire));
            } else if (!neighborConducts) {
                signal = Math.max(signal, wireSignal(level, Direction.DOWN.relative(neighbor), wire));
            }
        }

        return Math.max(0, signal - 1);
    }

    private static int wireSignal(Level level, Vector3i position, BlockType wire) {
        BlockState state = level.getBlockState(position);
        return state.getType() == wire ? state.ensureTrait(BlockTraits.REDSTONE_SIGNAL) : 0;
    }

    private static void updateNeighborsOfNeighboringWires(Level level, Vector3i position, BlockType wire) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            checkCornerChangeAt(level, direction.relative(position), wire);
        }

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vector3i target = direction.relative(position);
            checkCornerChangeAt(level, conducts(level, target) ? Direction.UP.relative(target) : Direction.DOWN.relative(target), wire);
        }
    }

    private static void checkCornerChangeAt(Level level, Vector3i position, BlockType wire) {
        if (level.getBlockState(position).getType() != wire) {
            return;
        }

        level.updateNeighborsAt(position, wire);
        for (Direction direction : Direction.values()) {
            level.updateNeighborsAt(direction.relative(position), wire);
        }
    }

    private static void updateOnShapeChange(Level level, Vector3i position, BlockState oldState, BlockState newState) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vector3i relative = direction.relative(position);
            if (oldState.ensureTrait(sideTrait(direction)).isConnected() != newState.ensureTrait(sideTrait(direction)).isConnected()
                    && conducts(level, relative)) {
                level.updateNeighborsAtExceptFromFacing(relative, newState.getType(), direction.getOpposite());
            }
        }
    }

    private static BlockState connectionState(Level level, Vector3i position, BlockState state) {
        boolean wasDot = isDot(state);
        BlockState resolved = missingConnections(level, position, withAllSides(state, RedstoneSide.NONE));
        if (wasDot && isDot(resolved)) {
            return resolved;
        }

        boolean north = resolved.ensureTrait(BlockTraits.REDSTONE_NORTH).isConnected();
        boolean south = resolved.ensureTrait(BlockTraits.REDSTONE_SOUTH).isConnected();
        boolean east = resolved.ensureTrait(BlockTraits.REDSTONE_EAST).isConnected();
        boolean west = resolved.ensureTrait(BlockTraits.REDSTONE_WEST).isConnected();
        boolean northSouthEmpty = !north && !south;
        boolean eastWestEmpty = !east && !west;
        if (!west && northSouthEmpty) {
            resolved = resolved.withTrait(BlockTraits.REDSTONE_WEST, RedstoneSide.SIDE);
        }

        if (!east && northSouthEmpty) {
            resolved = resolved.withTrait(BlockTraits.REDSTONE_EAST, RedstoneSide.SIDE);
        }

        if (!north && eastWestEmpty) {
            resolved = resolved.withTrait(BlockTraits.REDSTONE_NORTH, RedstoneSide.SIDE);
        }

        if (!south && eastWestEmpty) {
            resolved = resolved.withTrait(BlockTraits.REDSTONE_SOUTH, RedstoneSide.SIDE);
        }

        return resolved;
    }

    private static BlockState missingConnections(Level level, Vector3i position, BlockState state) {
        boolean canConnectUp = !conducts(level, Direction.UP.relative(position));
        BlockState resolved = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (!resolved.ensureTrait(sideTrait(direction)).isConnected()) {
                resolved = resolved.withTrait(sideTrait(direction), connectingSide(level, position, direction, canConnectUp));
            }
        }

        return resolved;
    }

    private static RedstoneSide connectingSide(Level level, Vector3i position, Direction direction) {
        return connectingSide(level, position, direction, !conducts(level, Direction.UP.relative(position)));
    }

    private static RedstoneSide connectingSide(Level level, Vector3i position, Direction direction, boolean canConnectUp) {
        Vector3i relative = direction.relative(position);
        BlockState relativeState = level.getBlockState(relative);
        if (canConnectUp) {
            boolean placeableAbove = relativeState.is(BlockTags.TRAPDOOR) || canSurviveOn(level, relative, relativeState);
            if (placeableAbove && connectsTo(level, Direction.UP.relative(relative), null)) {
                return BlockSupport.isFaceSturdy(level, relative, direction.getOpposite()) ? RedstoneSide.UP : RedstoneSide.SIDE;
            }
        }

        if (!connectsTo(level, relative, direction)
                && (conducts(level, relative) || !connectsTo(level, Direction.DOWN.relative(relative), null))) {
            return RedstoneSide.NONE;
        }

        return RedstoneSide.SIDE;
    }

    private static boolean connectsTo(Level level, Vector3i position, @Nullable Direction direction) {
        Block block = level.getBlock(position);
        return block.requireComponent(BlockComponents.CONNECTS_TO_REDSTONE_WIRE).execute(block, direction);
    }

    private static boolean canSurviveOn(Level level, Vector3i position, BlockState state) {
        return CloudBlockRegistry.get().requireComponent(state.getType(), BlockComponents.SUPPORTS_REDSTONE_WIRE)
                || BlockSupport.isFaceSturdy(level, position, Direction.UP);
    }

    private static boolean conducts(Level level, Vector3i position) {
        return level.isRedstoneConductor(level.getBlock(position));
    }

    private static BlockState withAllSides(BlockState state, RedstoneSide side) {
        return state.withTrait(BlockTraits.REDSTONE_NORTH, side)
                .withTrait(BlockTraits.REDSTONE_EAST, side)
                .withTrait(BlockTraits.REDSTONE_SOUTH, side)
                .withTrait(BlockTraits.REDSTONE_WEST, side);
    }

    private static boolean isCross(BlockState state) {
        return state.ensureTrait(BlockTraits.REDSTONE_NORTH).isConnected()
                && state.ensureTrait(BlockTraits.REDSTONE_SOUTH).isConnected()
                && state.ensureTrait(BlockTraits.REDSTONE_EAST).isConnected()
                && state.ensureTrait(BlockTraits.REDSTONE_WEST).isConnected();
    }

    private static boolean isDot(BlockState state) {
        return !state.ensureTrait(BlockTraits.REDSTONE_NORTH).isConnected()
                && !state.ensureTrait(BlockTraits.REDSTONE_SOUTH).isConnected()
                && !state.ensureTrait(BlockTraits.REDSTONE_EAST).isConnected()
                && !state.ensureTrait(BlockTraits.REDSTONE_WEST).isConnected();
    }

    private static final class SignalState {
        private boolean emits = true;
    }

    private record HashedPosition(Vector3i position) {

        @Override
        public int hashCode() {
            return (this.position.getY() + this.position.getZ() * 31) * 31 + this.position.getX();
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof HashedPosition(Vector3i otherPosition) && this.position.equals(otherPosition);
        }
    }
}
