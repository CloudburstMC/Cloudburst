package org.cloudburstmc.server.blockentity;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.BlockShapeContext;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.MovingBlock;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.util.*;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.packet.BlockEntityDataPacket;
import org.cloudburstmc.server.block.component.PistonHeadBlockHandlers;
import org.cloudburstmc.server.block.util.Pistons;
import org.cloudburstmc.server.blockentity.data.CloudMovingBlockData;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.EntityInsideBlockScanner;
import org.cloudburstmc.server.entity.EntityMovementSegment;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.registry.VanillaBlockBehaviors;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MovingBlockEntity extends BaseBlockEntity implements MovingBlock {

    private static final float TICK_PROGRESS = 0.5f;
    private static final float PUSH_OFFSET = 0.01f;
    private static final float HEAD_THICKNESS = 4 / 16f;
    private static final float STICKY_TOP = 1.5000010000000001f;
    private static final float SHORT_ARM_PROGRESS = 0.25f;
    private static final ThreadLocal<Direction> NOCLIP = new ThreadLocal<>();

    private final CloudMovingBlockData persistenceState;

    @Getter
    private float previousProgress;
    @Getter
    private long lastTicked;
    private List<Vector3i> pulledBlocks = List.of();

    public MovingBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudMovingBlockData state = new CloudMovingBlockData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudMovingBlockData data() {
        return this.persistenceState;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        if (tag.containsKey("movingBlockId") || tag.containsKey("movingBlockData")) {
            throw new UnsupportedOperationException("Numeric moving block data is no longer supported");
        }

        data().setPiston(Vector3i.from(tag.getInt("pistonPosX", 0), tag.getInt("pistonPosY", 0),
                tag.getInt("pistonPosZ", 0)));
        data().setDirection(Direction.fromIndex(tag.getInt("facing", Direction.DOWN.getIndex())));
        this.previousProgress = data().getProgress();
    }

    @Override
    protected void saveCustom(NbtMapBuilder tag) {
        this.savePiston(tag);
        tag.putInt("facing", data().getDirection().getIndex());
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        this.savePiston(tag);
    }

    private void savePiston(NbtMapBuilder tag) {
        Vector3i piston = data().getPiston();
        if (piston != null) {
            tag.putInt("pistonPosX", piston.getX());
            tag.putInt("pistonPosY", piston.getY());
            tag.putInt("pistonPosZ", piston.getZ());
        }
    }

    @Override
    protected Set<String> customKeys() {
        return Set.of("pistonPosX", "pistonPosY", "pistonPosZ", "facing");
    }

    @Override
    public boolean isSpawnable() {
        return !data().isSource() || !data().isExtending();
    }

    public void start(BlockState movedState, @Nullable NbtMap movedEntity, Direction direction, boolean extending, boolean source, Vector3i piston) {
        data().setMovingBlock(movedState);
        data().setMovingBlockExtra(BlockStates.AIR);
        data().setMovingEntity(movedEntity);
        data().setDirection(direction);
        data().setExtending(extending);
        data().setSource(source);
        data().setPiston(piston);
        data().setProgress(0);
        this.previousProgress = 0;
        this.setDirty();
    }

    public BlockState getMovedState() {
        return data().getMovingBlock();
    }

    public @Nullable NbtMap getMovedEntity() {
        return data().getMovingEntity();
    }

    public Vector3i getPiston() {
        return data().getPiston();
    }

    public Direction getDirection() {
        return data().getDirection();
    }

    public boolean isExtending() {
        return data().isExtending();
    }

    public boolean isSourcePiston() {
        return data().isSource();
    }

    public Direction getMovementDirection() {
        return this.isExtending() ? this.getDirection() : this.getDirection().getOpposite();
    }

    private float extendedProgress(float progress) {
        return this.isExtending() ? progress - 1 : 1 - progress;
    }

    @Override
    public @Nullable BlockState getClientBlockState() {
        return data().isSource() ? data().getMovingBlock() : null;
    }

    public void setPulledBlocks(List<Vector3i> pulled) {
        this.pulledBlocks = List.copyOf(pulled);
        this.queueClientUpdate();
    }

    @Override
    public BlockEntityDataPacket createUpdatePacket() {
        if (!data().isSource() || data().isExtending()) {
            return super.createUpdatePacket();
        }

        Pistons.PistonType piston = pistons().byBase(data().getMovingBlock().getType());
        BlockEntityDataPacket packet = new BlockEntityDataPacket();
        packet.setBlockPosition(this.getPosition());
        packet.setData(PistonBlockEntity.retractingClientTag(piston != null && piston.sticky(), this.pulledBlocks));
        return packet;
    }

    @Override
    public boolean onUpdate() {
        super.onUpdate();
        if (this.isClosed()) {
            return false;
        }

        this.tick();
        return !this.isClosed();
    }

    private void tick() {
        CloudLevel level = this.getLevel();
        Vector3i position = this.getPosition();
        this.lastTicked = level.getGameTime();
        this.previousProgress = data().getProgress();
        if (this.previousProgress >= 1) {
            this.close();
            this.finishArm(level);
            BlockState current = level.getBlockState(position);
            if (!pistons().isMovingBlock(current)) {
                return;
            }

            BlockState moved = this.getMovedState();
            BlockState updated = level.updateFromNeighbourShapes(position, moved);
            if (updated.getType() == BlockTypes.AIR) {
                level.setBlockState(position, moved, BlockUpdateFlags.SKIP_BLOCK_ENTITY_SIDE_EFFECTS
                        | BlockUpdateFlags.MOVED_BY_PISTON | BlockUpdateFlags.KNOWN_SHAPE | BlockUpdateFlags.SKIP_CLIENT_SYNC);
                this.restoreMovedEntity(level, position, moved);
                level.updateOrDestroy(position, moved, updated, BlockUpdateFlags.DEFAULT);
            } else {
                level.setBlockState(position, updated, BlockUpdateFlags.MOVED_BY_PISTON | BlockUpdateFlags.NEIGHBORS);
                this.restoreMovedEntity(level, position, updated);
                level.neighborChanged(position, updated.getType());
            }
            return;
        }

        float progress = data().getProgress() + TICK_PROGRESS;
        this.moveCollidedEntities(level, position, progress);
        this.moveStuckEntities(level, position, progress);
        data().setProgress(Math.min(progress, 1));
    }

    public void finalTick() {
        if (this.previousProgress >= 1 || this.isClosed()) {
            return;
        }

        CloudLevel level = this.getLevel();
        Vector3i position = this.getPosition();
        data().setProgress(1);
        this.previousProgress = 1;
        this.finishArm(level);
        this.close();
        if (!pistons().isMovingBlock(level.getBlockState(position))) {
            return;
        }

        BlockState placed = this.isSourcePiston() ? BlockStates.AIR : level.updateFromNeighbourShapes(position, this.getMovedState());
        level.setBlockState(position, placed, BlockUpdateFlags.DEFAULT);
        this.restoreMovedEntity(level, position, placed);
        level.neighborChanged(position, placed.getType());
    }

    @Override
    public void onBreak() {
        this.finalTick();
    }

    private void finishArm(CloudLevel level) {
        if (this.isSourcePiston() && this.isExtending() && data().getPiston() != null && level.getBlockEntity(data().getPiston()) instanceof PistonBlockEntity arm) {
            arm.setExtended(true);
        }
    }

    private void restoreMovedEntity(CloudLevel level, Vector3i position, BlockState placed) {
        NbtMap saved = this.getMovedEntity();
        if (saved == null || level.getBlockState(position) != placed) {
            return;
        }

        CloudBlockEntityRegistry registry = CloudBlockEntityRegistry.get();
        BlockEntityType<?> type = registry.getBlockEntityType(saved.getString("id"));
        if (!registry.isValid(type, placed) || !(level.getBlockEntity(position) instanceof BaseBlockEntity entity) || entity.getType() != type) {
            return;
        }

        entity.loadAdditionalData(saved.toBuilder()
                .putInt("x", position.getX())
                .putInt("y", position.getY())
                .putInt("z", position.getZ())
                .build());
    }

    private VoxelShape collisionRelatedShape(CloudLevel level, Vector3i position) {
        BlockState moved = this.getMovedState();
        if (!this.isExtending() && this.isSourcePiston() && pistons().byBase(moved.getType()) != null) {
            return PistonHeadBlockHandlers.shape(Pistons.pushDirection(moved), data().getProgress() > SHORT_ARM_PROGRESS);
        }
        return collisionShape(level, position, moved);
    }

    private void moveCollidedEntities(CloudLevel level, Vector3i position, float newProgress) {
        Direction movement = this.getMovementDirection();
        float deltaProgress = newProgress - data().getProgress();
        VoxelShape shape = this.collisionRelatedShape(level, position);
        if (shape.isEmpty()) {
            return;
        }

        BoundingBox box = this.moveByPositionAndProgress(position, shape.bounds());
        BoundingBox area = encompassing(movementArea(box, movement, deltaProgress), box);
        boolean causeBounce = pistons().bouncyBlocks().contains(this.getMovedState().getType());
        List<BoundingBox> shapeBoxes = shape.getBoundingBoxes();
        for (Entity entity : level.getNearbyEntities(area)) {
            if (entity.getPushReaction() == PushReaction.IGNORE_ENTITY || !(entity instanceof CloudEntity cloudEntity)) {
                continue;
            }

            if (causeBounce) {
                Vector3f motion = entity.getMotion();
                entity.setMotion(switch (movement.getAxis()) {
                    case X -> Vector3f.from(movement.getStepX(), motion.getY(), motion.getZ());
                    case Y -> Vector3f.from(motion.getX(), movement.getStepY(), motion.getZ());
                    case Z -> Vector3f.from(motion.getX(), motion.getY(), movement.getStepZ());
                });
            }

            float delta = 0;
            for (BoundingBox shapeBox : shapeBoxes) {
                BoundingBox moving = movementArea(this.moveByPositionAndProgress(position, shapeBox), movement, deltaProgress);
                BoundingBox entityBox = entity.getBoundingBox();
                if (moving.intersects(entityBox)) {
                    delta = Math.max(delta, movementOutOf(moving, movement, entityBox));
                    if (delta >= deltaProgress) {
                        break;
                    }
                }
            }

            if (delta > 0) {
                delta = Math.min(delta, deltaProgress) + PUSH_OFFSET;
                moveEntityByPiston(movement, cloudEntity, delta, movement);
                if (!this.isExtending() && this.isSourcePiston()) {
                    fixEntityWithinPistonBase(position, cloudEntity, movement, deltaProgress);
                }
            }
        }
    }

    private void moveStuckEntities(CloudLevel level, Vector3i position, float newProgress) {
        if (!pistons().entityStickyBlocks().contains(this.getMovedState().getType())) {
            return;
        }

        Direction movement = this.getMovementDirection();
        if (!movement.getAxis().isHorizontal()) {
            return;
        }

        float stickyTop = collisionShape(level, position, this.getMovedState()).bounds().getMaxY();
        BoundingBox box = this.moveByPositionAndProgress(position, new BoundingBox(0, stickyTop, 0, 1, STICKY_TOP, 1));
        float deltaProgress = newProgress - data().getProgress();
        for (Entity entity : level.getNearbyEntities(box, entity -> isStuck(box, entity, position))) {
            if (entity instanceof CloudEntity cloudEntity) {
                moveEntityByPiston(movement, cloudEntity, deltaProgress, movement);
            }
        }
    }

    private static boolean isStuck(BoundingBox box, Entity entity, Vector3i position) {
        if (entity.getPushReaction() != PushReaction.PUSH_PULL || !entity.isOnGround()) {
            return false;
        }

        if (entity instanceof CloudEntity cloudEntity && cloudEntity.getSupportingBlockPosition().filter(position::equals).isPresent()) {
            return true;
        }

        Vector3f entityPosition = entity.getPosition();
        return entityPosition.getX() >= box.getMinX() && entityPosition.getX() <= box.getMaxX()
                && entityPosition.getZ() >= box.getMinZ() && entityPosition.getZ() <= box.getMaxZ();
    }

    private static void moveEntityByPiston(Direction pistonDirection, CloudEntity entity, float delta, Direction movement) {
        NOCLIP.set(pistonDirection);
        try {
            BoundingBox previous = entity.getBoundingBox();
            entity.move(MovementType.PISTON, delta * movement.getStepX(), delta * movement.getStepY(), delta * movement.getStepZ());
            EntityInsideBlockScanner.scan(entity, List.of(new EntityMovementSegment(previous, entity.getBoundingBox())));
            entity.removeLatestMovementSegment();
        } finally {
            NOCLIP.remove();
        }
    }

    private static void fixEntityWithinPistonBase(Vector3i position, CloudEntity entity, Direction direction, float deltaProgress) {
        BoundingBox entityBox = entity.getBoundingBox();
        BoundingBox block = BoundingBox.unit(position);
        if (!entityBox.intersects(block)) {
            return;
        }

        Direction opposite = direction.getOpposite();
        float delta = movementOutOf(block, opposite, entityBox) + PUSH_OFFSET;
        float deltaIntersected = movementOutOf(block, opposite, intersection(entityBox, block)) + PUSH_OFFSET;
        if (Math.abs(delta - deltaIntersected) < PUSH_OFFSET) {
            delta = Math.min(delta, deltaProgress) + PUSH_OFFSET;
            moveEntityByPiston(direction, entity, delta, opposite);
        }
    }

    public VoxelShape getCollisionShape() {
        CloudLevel level = this.getLevel();
        Vector3i position = this.getPosition();
        BlockState moved = this.getMovedState();
        Pistons.PistonType piston = pistons().byBase(moved.getType());
        VoxelShape baseShape = !this.isExtending() && this.isSourcePiston() && piston != null
                ? extendedBaseShape(Pistons.pushDirection(moved))
                : CloudVoxelShapes.empty();
        float progress = data().getProgress();
        if (progress < 1 && NOCLIP.get() == this.getMovementDirection()) {
            return baseShape;
        }

        VoxelShape shape = this.isSourcePiston()
                ? PistonHeadBlockHandlers.shape(this.getDirection(), this.isExtending() != 1 - progress < SHORT_ARM_PROGRESS)
                : collisionShape(level, position, moved);
        float extended = this.extendedProgress(progress);
        Direction direction = this.getDirection();
        VoxelShape movedShape = shape
                .move(extended * direction.getStepX(), extended * direction.getStepY(), extended * direction.getStepZ());
        return union(baseShape, movedShape);
    }

    private static VoxelShape collisionShape(CloudLevel level, Vector3i position, BlockState state) {
        return CloudBlockRegistry.get().requireComponent(state.getType(), BlockComponents.GET_COLLISION_SHAPE)
                .execute(state, BlockShapeContext.at(level, position), CollisionContext.empty());
    }

    private static VoxelShape extendedBaseShape(Direction push) {
        return switch (push) {
            case DOWN -> CloudVoxelShapes.box(0, HEAD_THICKNESS, 0, 1, 1, 1);
            case UP -> CloudVoxelShapes.box(0, 0, 0, 1, 1 - HEAD_THICKNESS, 1);
            case NORTH -> CloudVoxelShapes.box(0, 0, HEAD_THICKNESS, 1, 1, 1);
            case SOUTH -> CloudVoxelShapes.box(0, 0, 0, 1, 1, 1 - HEAD_THICKNESS);
            case WEST -> CloudVoxelShapes.box(HEAD_THICKNESS, 0, 0, 1, 1, 1);
            case EAST -> CloudVoxelShapes.box(0, 0, 0, 1 - HEAD_THICKNESS, 1, 1);
        };
    }

    private static VoxelShape union(VoxelShape first, VoxelShape second) {
        if (first.isEmpty()) {
            return second;
        }
        if (second.isEmpty()) {
            return first;
        }

        List<BoundingBox> boxes = new ArrayList<>(first.getBoundingBoxes());
        boxes.addAll(second.getBoundingBoxes());
        float[] packed = new float[boxes.size() * 6];
        for (int i = 0; i < boxes.size(); i++) {
            BoundingBox box = boxes.get(i);
            packed[i * 6] = box.getMinX();
            packed[i * 6 + 1] = box.getMinY();
            packed[i * 6 + 2] = box.getMinZ();
            packed[i * 6 + 3] = box.getMaxX();
            packed[i * 6 + 4] = box.getMaxY();
            packed[i * 6 + 5] = box.getMaxZ();
        }
        return CloudVoxelShapes.fromBoxes(packed);
    }

    private BoundingBox moveByPositionAndProgress(Vector3i position, BoundingBox box) {
        float current = this.extendedProgress(data().getProgress());
        Direction direction = this.getDirection();
        return box.move(position.getX() + current * direction.getStepX(),
                position.getY() + current * direction.getStepY(),
                position.getZ() + current * direction.getStepZ());
    }

    private static BoundingBox movementArea(BoundingBox box, Direction direction, float amount) {
        float delta = amount * direction.getAxisDirection().getStep();
        float min = Math.min(delta, 0);
        float max = Math.max(delta, 0);
        return switch (direction) {
            case WEST -> new BoundingBox(box.getMinX() + min, box.getMinY(), box.getMinZ(), box.getMinX() + max, box.getMaxY(), box.getMaxZ());
            case EAST -> new BoundingBox(box.getMaxX() + min, box.getMinY(), box.getMinZ(), box.getMaxX() + max, box.getMaxY(), box.getMaxZ());
            case DOWN -> new BoundingBox(box.getMinX(), box.getMinY() + min, box.getMinZ(), box.getMaxX(), box.getMinY() + max, box.getMaxZ());
            case UP -> new BoundingBox(box.getMinX(), box.getMaxY() + min, box.getMinZ(), box.getMaxX(), box.getMaxY() + max, box.getMaxZ());
            case NORTH -> new BoundingBox(box.getMinX(), box.getMinY(), box.getMinZ() + min, box.getMaxX(), box.getMaxY(), box.getMinZ() + max);
            case SOUTH -> new BoundingBox(box.getMinX(), box.getMinY(), box.getMaxZ() + min, box.getMaxX(), box.getMaxY(), box.getMaxZ() + max);
        };
    }

    private static float movementOutOf(BoundingBox outside, Direction movement, BoundingBox box) {
        return switch (movement) {
            case EAST -> outside.getMaxX() - box.getMinX();
            case WEST -> box.getMaxX() - outside.getMinX();
            case UP -> outside.getMaxY() - box.getMinY();
            case DOWN -> box.getMaxY() - outside.getMinY();
            case SOUTH -> outside.getMaxZ() - box.getMinZ();
            case NORTH -> box.getMaxZ() - outside.getMinZ();
        };
    }

    private static BoundingBox encompassing(BoundingBox first, BoundingBox second) {
        return new BoundingBox(Math.min(first.getMinX(), second.getMinX()), Math.min(first.getMinY(), second.getMinY()),
                Math.min(first.getMinZ(), second.getMinZ()), Math.max(first.getMaxX(), second.getMaxX()),
                Math.max(first.getMaxY(), second.getMaxY()), Math.max(first.getMaxZ(), second.getMaxZ()));
    }

    private static BoundingBox intersection(BoundingBox first, BoundingBox second) {
        return new BoundingBox(Math.max(first.getMinX(), second.getMinX()), Math.max(first.getMinY(), second.getMinY()),
                Math.max(first.getMinZ(), second.getMinZ()), Math.min(first.getMaxX(), second.getMaxX()),
                Math.min(first.getMaxY(), second.getMaxY()), Math.min(first.getMaxZ(), second.getMaxZ()));
    }

    private static Pistons pistons() {
        return VanillaBlockBehaviors.PISTONS;
    }
}
