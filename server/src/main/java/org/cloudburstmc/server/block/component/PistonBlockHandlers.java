package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.event.block.BlockPistonEvent;
import org.cloudburstmc.api.event.block.BlockPistonExtendEvent;
import org.cloudburstmc.api.event.block.BlockPistonRetractEvent;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.PushReaction;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.CloudBlock;
import org.cloudburstmc.server.block.util.PistonStructureResolver;
import org.cloudburstmc.server.block.util.Pistons;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.blockentity.MovingBlockEntity;
import org.cloudburstmc.server.blockentity.PistonBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@UtilityClass
public class PistonBlockHandlers {

    private static final int TRIGGER_EXTEND = 0;
    private static final int TRIGGER_CONTRACT = 1;
    private static final int TRIGGER_DROP = 2;
    private static final float HALF_WAY = 0.5f;
    private static final float HEAD_DEPTH = 4 / 16f;
    private static final int QUIET_REMOVE_FLAGS = BlockUpdateFlags.SKIP_BLOCK_ENTITY_SIDE_EFFECTS | BlockUpdateFlags.KNOWN_SHAPE;
    private static final int MOVING_PLACE_FLAGS = BlockUpdateFlags.SKIP_BLOCK_ENTITY_SIDE_EFFECTS | BlockUpdateFlags.MOVED_BY_PISTON;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, _, _) -> player == null
            ? state
            : Pistons.withPushDirection(state, PlacementSupport.facingToward(player, block.getPosition()));

    public static final BlockShapeHandler GET_OUTLINE_SHAPE = new BlockShapeHandler() {
        @Override
        public VoxelShape execute(BlockState state, BlockShapeContext context) {
            return shape(state, context);
        }

        @Override
        public ShapeContextRequirement contextRequirement() {
            return ShapeContextRequirement.BLOCK_ENTITY;
        }
    };

    public static final CollisionShapeHandler GET_COLLISION_SHAPE = new CollisionShapeHandler() {
        @Override
        public VoxelShape execute(BlockState state, BlockShapeContext context, CollisionContext entity) {
            return shape(state, context);
        }

        @Override
        public ShapeContextRequirement contextRequirement() {
            return ShapeContextRequirement.BLOCK_ENTITY;
        }
    };

    public static ComplexBlockHandler placed(Pistons pistons, Pistons.PistonType piston) {
        return block -> {
            PistonBlockEntity arm = arm(block.getLevel(), block.getPosition());
            if (arm != null) {
                arm.setSticky(piston.sticky());
            }

            checkIfExtend(pistons, block);
        };
    }

    public static NeighborBlockHandler neighborChanged(Pistons pistons) {
        return (block, _, _) -> checkIfExtend(pistons, block);
    }

    public static BlockEventHandler blockEvent(Pistons pistons, Pistons.PistonType piston) {
        return (block, event, data) -> triggerEvent(pistons, piston, block, event, data);
    }

    private static VoxelShape shape(BlockState state, BlockShapeContext context) {
        if (context.isEmpty() || !Pistons.isExtended(context.level(), context.position())) {
            return CloudVoxelShapes.block();
        }

        return switch (Pistons.pushDirection(state)) {
            case DOWN -> CloudVoxelShapes.box(0, HEAD_DEPTH, 0, 1, 1, 1);
            case UP -> CloudVoxelShapes.box(0, 0, 0, 1, 1 - HEAD_DEPTH, 1);
            case NORTH -> CloudVoxelShapes.box(0, 0, HEAD_DEPTH, 1, 1, 1);
            case SOUTH -> CloudVoxelShapes.box(0, 0, 0, 1, 1, 1 - HEAD_DEPTH);
            case WEST -> CloudVoxelShapes.box(HEAD_DEPTH, 0, 0, 1, 1, 1);
            case EAST -> CloudVoxelShapes.box(0, 0, 0, 1 - HEAD_DEPTH, 1, 1);
        };
    }

    private static void checkIfExtend(Pistons pistons, Block block) {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        Direction direction = Pistons.pushDirection(state);
        boolean extend = hasNeighborSignal(level, position, direction);
        boolean extended = Pistons.isExtended(level, position);

        if (extend && !extended) {
            if (new PistonStructureResolver(pistons, level, position, direction, true).resolve()) {
                level.blockEvent(position, state.getType(), TRIGGER_EXTEND, direction.getIndex());
            }
        } else if (!extend && extended) {
            Vector3i pushedPosition = direction.relative(position, 2);
            int event = isPushInProgress(pistons, level, pushedPosition, direction) ? TRIGGER_DROP : TRIGGER_CONTRACT;
            level.blockEvent(position, state.getType(), event, direction.getIndex());
        }
    }

    private static boolean isPushInProgress(Pistons pistons, Level level, Vector3i position, Direction direction) {
        if (!pistons.isMovingBlock(level.getBlockState(position))
                || !(level.getBlockEntity(position) instanceof MovingBlockEntity moving)
                || moving.getDirection() != direction
                || !moving.isExtending()) {
            return false;
        }

        return moving.getPreviousProgress() < HALF_WAY
                || level.getGameTime() == moving.getLastTicked()
                || level instanceof CloudLevel cloudLevel && cloudLevel.isHandlingTick();
    }

    private static boolean hasNeighborSignal(Level level, Vector3i position, Direction pushDirection) {
        for (Direction direction : Direction.values()) {
            if (direction != pushDirection && level.hasSignal(direction.relative(position), direction)) {
                return true;
            }
        }

        if (level.hasSignal(position, Direction.DOWN)) {
            return true;
        }

        Vector3i above = Direction.UP.relative(position);
        for (Direction direction : Direction.values()) {
            if (direction != Direction.DOWN && level.hasSignal(direction.relative(above), direction)) {
                return true;
            }
        }

        return false;
    }

    private static boolean triggerEvent(Pistons pistons, Pistons.PistonType piston, Block block, int event, int data) {
        if (!(block.getLevel() instanceof CloudLevel level)) {
            return false;
        }

        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        Direction direction = Pistons.pushDirection(state);
        boolean extend = hasNeighborSignal(level, position, direction);

        if (extend && (event == TRIGGER_CONTRACT || event == TRIGGER_DROP)) {
            PistonBlockEntity arm = arm(level, position);
            if (arm != null && !arm.isExtended()) {
                arm.setExtended(true);
                extendedChanged(level, position, state, BlockUpdateFlags.CLIENTS);
            }

            return false;
        }

        if (event == TRIGGER_EXTEND) {
            return extend && extend(pistons, piston, level, position, state, direction);
        }

        return retract(pistons, piston, block, level, direction, event, data);
    }

    private static boolean extend(Pistons pistons, Pistons.PistonType piston, CloudLevel level, Vector3i position, BlockState state, Direction direction) {
        PistonStructureResolver movement = new PistonStructureResolver(pistons, level, position, direction, true);
        if (!movement.resolve() || isPistonEventCancelled(level, new BlockPistonExtendEvent(level.getBlock(position), affectedBlocks(level, movement), direction, piston.sticky()))) {
            return false;
        }

        List<Vector3i> moved = moveBlocks(pistons, piston, level, position, direction, true, movement);
        PistonBlockEntity arm = arm(level, position);
        if (arm != null) {
            arm.startExtending(moved);
        }

        extendedChanged(level, position, state, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.MOVED_BY_PISTON | BlockUpdateFlags.NEIGHBORS);
        playSound(level, position, state, SoundEvent.PISTON_OUT);
        level.sendGameEvent(GameEvents.BLOCK_ACTIVATE, position, GameEventContext.of(level.getBlockState(position)));
        return true;
    }

    private static boolean retract(Pistons pistons, Pistons.PistonType piston, Block block, CloudLevel level, Direction direction, int event, int data) {
        Vector3i position = block.getPosition();
        Vector3i headPosition = direction.relative(position);
        Vector3i pulledPosition = direction.relative(position, 2);
        MovingBlockEntity extending = piston.sticky() ? extendingBlock(pistons, level, pulledPosition, direction) : null;
        PistonStructureResolver movement = null;
        if (piston.sticky() && event == TRIGGER_CONTRACT && extending == null) {
            movement = resolvePull(pistons, level, position, direction, pulledPosition);
        }

        if (isPistonEventCancelled(level, new BlockPistonRetractEvent(block, affectedBlocks(level, movement), movement == null ? direction : movement.getPushDirection(), piston.sticky()))) {
            return false;
        }

        if (level.getBlockEntity(headPosition) instanceof MovingBlockEntity moving) {
            moving.finalTick();
        }

        BlockState movingState = pistons.movingBlock().getDefaultState();
        level.setBlockState(position, movingState, QUIET_REMOVE_FLAGS);

        BlockState retracted = Pistons.withPushDirection(piston.base().getDefaultState(), Direction.fromIndex(data & 7));
        newMovingBlock(level, position, retracted, null, direction, false, true, position);
        level.updateNeighborsAt(position, movingState.getType());
        level.updateNeighbourShapes(position, movingState, BlockUpdateFlags.CLIENTS);

        if (extending != null) {
            extending.finalTick();
        } else if (movement != null) {
            List<Vector3i> pulled = moveBlocks(pistons, piston, level, position, direction, false, movement);
            if (level.getBlockEntity(position) instanceof MovingBlockEntity base) {
                base.setPulledBlocks(pulled);
            }
        } else {
            removeHead(level, headPosition);
        }

        playSound(level, position, block.getState(), SoundEvent.PISTON_IN);
        level.sendGameEvent(GameEvents.BLOCK_DEACTIVATE, position, GameEventContext.of(movingState));
        return true;
    }

    private static @Nullable MovingBlockEntity extendingBlock(Pistons pistons, CloudLevel level, Vector3i position, Direction direction) {
        if (pistons.isMovingBlock(level.getBlockState(position)) && level.getBlockEntity(position) instanceof MovingBlockEntity moving && moving.getDirection() == direction && moving.isExtending()) {
            return moving;
        }

        return null;
    }

    private static @Nullable PistonStructureResolver resolvePull(Pistons pistons, CloudLevel level, Vector3i position, Direction direction, Vector3i pulledPosition) {
        BlockState pulled = level.getBlockState(pulledPosition);
        if (pulled.getType() == BlockTypes.AIR
                || !pistons.isPushable(pulled, level, pulledPosition, direction.getOpposite(), false, direction)
                || (Pistons.pushReaction(pulled) != PushReaction.PUSH_PULL && pistons.byBase(pulled.getType()) == null)) {
            return null;
        }

        PistonStructureResolver movement = new PistonStructureResolver(pistons, level, position, direction, false);
        return movement.resolve() ? movement : null;
    }

    private static List<Block> affectedBlocks(CloudLevel level, @Nullable PistonStructureResolver movement) {
        return movement == null ? List.of() : Stream.concat(movement.getToPush().stream(), movement.getToDestroy().stream()).map(level::getBlock).toList();
    }

    private static boolean isPistonEventCancelled(CloudLevel level, BlockPistonEvent event) {
        level.getServer().getEventManager().fire(event);
        return event.cancellation().isCancelled();
    }

    private static List<Vector3i> moveBlocks(Pistons pistons, Pistons.PistonType piston, CloudLevel level, Vector3i pistonPosition, Direction direction, boolean extending, PistonStructureResolver movement) {
        Vector3i headPosition = direction.relative(pistonPosition);
        if (!extending && pistons.byHead(level.getBlockState(headPosition).getType()) != null) {
            level.setBlockState(headPosition, BlockStates.AIR, QUIET_REMOVE_FLAGS);
        }

        List<Vector3i> toPush = movement.getToPush();
        List<Vector3i> toDestroy = movement.getToDestroy();
        Direction pushDirection = movement.getPushDirection();

        Map<PositionKey, BlockState> deleteAfterMove = new HashMap<>();
        List<BlockState> toPushStates = new ArrayList<>(toPush.size());
        List<NbtMap> toPushEntities = new ArrayList<>(toPush.size());
        for (Vector3i position : toPush) {
            BlockState state = level.getBlockState(position);
            toPushStates.add(state);
            toPushEntities.add(pistons.byBase(state.getType()) == null ? savedEntity(level, position) : null);
            deleteAfterMove.put(new PositionKey(position), state);
        }

        List<BlockState> toUpdate = new ArrayList<>(toPush.size() + toDestroy.size());
        for (int i = toDestroy.size() - 1; i >= 0; i--) {
            Vector3i position = toDestroy.get(i);
            Block destroyed = level.getBlock(position);
            BlockState destroyedState = destroyed.getState();
            level.dropResources(destroyed, pistonPosition);

            if (!destroyedState.is(BlockTags.FIRE)) {
                Vector3f center = position.toFloat().add(0.5f, 0.5f, 0.5f);
                level.addChunkPacket(center, LevelEffectPacketFactory.blockDestruction(center, destroyedState, true));
            }

            level.setBlockState(position, BlockStates.AIR, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);
            level.sendGameEvent(GameEvents.BLOCK_DESTROY, position, GameEventContext.of(destroyedState));
            toUpdate.add(destroyedState);
        }

        BlockState movingState = pistons.movingBlock().getDefaultState();
        for (int i = toPush.size() - 1; i >= 0; i--) {
            Vector3i position = toPush.get(i);
            BlockState state = level.getBlockState(position);
            Vector3i destination = pushDirection.relative(position);
            deleteAfterMove.remove(new PositionKey(destination));
            level.setBlockState(destination, movingState, MOVING_PLACE_FLAGS);
            newMovingBlock(level, destination, toPushStates.get(i), toPushEntities.get(i), direction, extending, false, pistonPosition);
            toUpdate.add(state);
        }

        BlockState head = Pistons.withPushDirection(piston.head().getDefaultState(), direction);
        if (extending) {
            deleteAfterMove.remove(new PositionKey(headPosition));
            level.setBlockState(headPosition, movingState, MOVING_PLACE_FLAGS);
            newMovingBlock(level, headPosition, head, null, direction, true, true, pistonPosition);
        }

        for (PositionKey key : deleteAfterMove.keySet()) {
            level.setBlockState(key.position(), BlockStates.AIR, MOVING_PLACE_FLAGS | BlockUpdateFlags.KNOWN_SHAPE);
        }

        for (Map.Entry<PositionKey, BlockState> entry : deleteAfterMove.entrySet()) {
            Vector3i position = entry.getKey().position();
            level.updateIndirectNeighbourShapes(position, entry.getValue(), BlockUpdateFlags.CLIENTS);
            level.updateNeighbourShapes(position, BlockStates.AIR, BlockUpdateFlags.CLIENTS);
            level.updateIndirectNeighbourShapes(position, BlockStates.AIR, BlockUpdateFlags.CLIENTS);
        }

        int updateIndex = 0;
        for (int i = toDestroy.size() - 1; i >= 0; i--) {
            BlockState state = toUpdate.get(updateIndex++);
            Vector3i position = toDestroy.get(i);
            Block removed = new CloudBlock(level, position, new BlockState[]{state, level.getBlockState(position, BlockLayer.SECONDARY)});
            removed.requireComponent(BlockComponents.ON_REMOVE).execute(removed, false);
            level.updateIndirectNeighbourShapes(position, state, BlockUpdateFlags.CLIENTS);
            level.updateNeighborsAt(position, state.getType());
        }

        for (int i = toPush.size() - 1; i >= 0; i--) {
            level.updateNeighborsAt(toPush.get(i), toUpdate.get(updateIndex++).getType());
        }

        if (extending) {
            level.updateNeighborsAt(headPosition, head.getType());
        }

        return List.copyOf(toPush);
    }

    private static void newMovingBlock(CloudLevel level, Vector3i position, BlockState moved, @Nullable NbtMap movedEntity,
                                       Direction direction, boolean extending, boolean source, Vector3i piston) {
        BlockEntity existing = level.getBlockEntity(position);
        if (existing != null) {
            existing.close();
        }

        BlockEntity created = CloudBlockEntityRegistry.get().newEntity(BlockEntityTypes.MOVING_BLOCK, level.getChunk(position), position);
        if (created instanceof MovingBlockEntity moving) {
            moving.start(moved, movedEntity, direction, extending, source, piston);
        }
    }

    private static @Nullable NbtMap savedEntity(CloudLevel level, Vector3i position) {
        return level.getBlockEntity(position) instanceof BaseBlockEntity entity && !entity.isClosed() ? entity.getServerTag() : null;
    }

    private static void removeHead(CloudLevel level, Vector3i position) {
        level.setBlockState(position, BlockStates.AIR, BlockUpdateFlags.DEFAULT);
    }

    private static @Nullable PistonBlockEntity arm(Level level, Vector3i position) {
        return level.getBlockEntity(position) instanceof PistonBlockEntity arm && !arm.isClosed() ? arm : null;
    }

    private static void extendedChanged(CloudLevel level, Vector3i position, BlockState state, int flags) {
        if (BlockUpdateFlags.has(flags, BlockUpdateFlags.NEIGHBORS)) {
            level.updateNeighborsAt(position, state.getType());
        }

        level.updateNeighbourShapes(position, state, flags & ~BlockUpdateFlags.NEIGHBORS);
    }

    private static void playSound(CloudLevel level, Vector3i position, BlockState state, SoundEvent sound) {
        level.addLevelSoundEvent(position, sound, BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId());
    }

    private record PositionKey(Vector3i position) {

        @Override
        public boolean equals(Object other) {
            return other instanceof PositionKey(Vector3i otherPosition) && otherPosition.equals(this.position);
        }

        @Override
        public int hashCode() {
            return (this.position.getY() + this.position.getZ() * 31) * 31 + this.position.getX();
        }
    }
}
