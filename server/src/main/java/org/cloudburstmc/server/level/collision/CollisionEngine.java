package org.cloudburstmc.server.level.collision;

import lombok.RequiredArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.BlockShapeContext;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.math.GenericMath;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.*;
import java.util.function.Predicate;

@RequiredArgsConstructor
public class CollisionEngine {
    private static final float COLLISION_EPSILON = 1.0E-7f;

    private final CloudLevel level;

    public boolean hasCollision(@Nullable Entity entity, BoundingBox boundingBox, boolean includeEntities) {
        return this.hasBlockCollision(entity, boundingBox) || includeEntities && this.hasEntityCollision(entity, boundingBox);
    }

    public boolean hasBlockCollision(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.scanBlockCollisions(entity, boundingBox, shape -> true);
    }

    public boolean hasBlockCollision(@Nullable Entity entity, BlockState state, Vector3i position, BoundingBox boundingBox) {
        VoxelShape collisionShape = this.level.getServer().getBlockRegistry()
                .requireComponent(state.getType(), BlockComponents.GET_COLLISION_SHAPE)
                .execute(state, BlockShapeContext.at(this.level, position), CollisionContext.of(entity));
        return !collisionShape.isEmpty() && collisionShape.overlaps(boundingBox, position.getX(), position.getY(), position.getZ());
    }

    public boolean collidesWithSuffocatingBlock(@Nullable Entity entity, BoundingBox boundingBox) {
        BlockCollisionIterator collisions = new BlockCollisionIterator(entity, boundingBox, true);
        while (collisions.hasNext()) {
            if (!collisions.next().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public Iterable<VoxelShape> getBlockCollisions(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.getBlockCollisions(CollisionContext.of(entity), boundingBox);
    }

    public List<VoxelShape> getEntityCollisions(@Nullable Entity entity, BoundingBox boundingBox) {
        if (entity == null || !entity.canCollide()) {
            return List.of();
        }

        List<VoxelShape> shapes = new ArrayList<>();
        for (Entity other : this.level.getCollidingEntities(entity, boundingBox.inflate(0.25f, 0.25f, 0.25f))) {
            if (entity.canCollideWith(other)) {
                BoundingBox box = other.getBoundingBox();
                shapes.add(CloudVoxelShapes.box(
                        box.getMinX(), box.getMinY(), box.getMinZ(),
                        box.getMaxX(), box.getMaxY(), box.getMaxZ()
                ));
            }
        }

        return List.copyOf(shapes);
    }

    public boolean hasEntityCollision(@Nullable Entity entity, BoundingBox boundingBox) {
        for (VoxelShape shape : this.getEntityCollisions(entity, boundingBox)) {
            if (shape.overlaps(boundingBox, 0, 0, 0)) {
                return true;
            }
        }

        return false;
    }

    public boolean hasEntityCollision(@Nullable Entity entity, VoxelShape shape, Vector3i position) {
        return shape.anyBox(position.getX(), position.getY(), position.getZ(), (minX, minY, minZ, maxX, maxY, maxZ) ->
                this.hasEntityCollision(entity, new BoundingBox(minX, minY, minZ, maxX, maxY, maxZ)));
    }

    public boolean hasPlacementObstruction(VoxelShape shape, Vector3i position) {
        if (shape.isEmpty()) {
            return false;
        }

        BoundingBox bounds = shape.bounds().move(position.toFloat());
        for (Entity entity : this.level.getNearbyEntities(bounds)) {
            if (entity instanceof CloudEntity cloudEntity && !cloudEntity.isClosed() && cloudEntity.blocksBuilding()
                    && !(entity instanceof Player player && player.isSpectator())
                    && shape.overlaps(entity.getBoundingBox(), position.getX(), position.getY(), position.getZ())) {
                return true;
            }
        }

        return false;
    }

    public Optional<Vector3i> findSupportingBlock(Entity entity, BoundingBox boundingBox) {
        CollisionContext context = CollisionContext.of(entity);
        Vector3f entityPosition = entity.getPosition();
        Vector3i support = null;
        float supportDistance = Float.MAX_VALUE;

        for (BlockPosition position : this.intersectingBlockPositions(boundingBox)) {
            Block block = this.level.getLoadedBlock(position.x(), position.y(), position.z());
            if (block == null) {
                continue;
            }

            BlockState state = block.getState();
            VoxelShape collisionShape = block.requireComponent(BlockComponents.GET_COLLISION_SHAPE)
                    .execute(state, BlockShapeContext.at(this.level, Vector3i.from(position.x(), position.y(), position.z())), context);
            if (collisionShape.isEmpty() || !collisionShape.overlaps(boundingBox, position.x(), position.y(), position.z())) {
                continue;
            }

            float dx = entityPosition.getX() - (position.x() + 0.5f);
            float dy = entityPosition.getY() - (position.y() + 0.5f);
            float dz = entityPosition.getZ() - (position.z() + 0.5f);
            float distance = dx * dx + dy * dy + dz * dz;
            if (distance < supportDistance || distance == supportDistance && compareBlockPosition(position, support) > 0) {
                support = Vector3i.from(position.x(), position.y(), position.z());
                supportDistance = distance;
            }
        }

        return Optional.ofNullable(support);
    }

    public Vector3f collideBoundingBox(@Nullable Entity entity, Vector3f movement, BoundingBox boundingBox) {
        return this.collideBoundingBox(entity, movement, boundingBox, true);
    }

    public Vector3f collideBoundingBox(@Nullable Entity entity, Vector3f movement, BoundingBox boundingBox, boolean includeEntities) {
        BoundingBox searchBox = boundingBox.expandTowards(movement);
        CollisionContext context = CollisionContext.of(entity, movement.getY() < 0);
        List<VoxelShape> collisions = this.collectCollisions(entity, searchBox, context, includeEntities);
        return CloudVoxelShapes.collide(boundingBox, collisions, movement);
    }

    public Vector3f collideWithStep(@Nullable Entity entity, Vector3f movement, Vector3f clippedMovement, BoundingBox boundingBox, float maxStepHeight, boolean includeEntities) {
        boolean collidedDown = movement.getY() < 0 && movement.getY() != clippedMovement.getY();
        BoundingBox groundedBox = collidedDown ? boundingBox.move(0, clippedMovement.getY(), 0) : boundingBox;
        BoundingBox searchBox = groundedBox.expandTowards(movement.getX(), maxStepHeight, movement.getZ());
        if (!collidedDown) {
            searchBox = searchBox.expandTowards(0, -1.0E-5f, 0);
        }

        List<VoxelShape> collisions = this.collectCollisions(entity, searchBox, CollisionContext.of(entity), includeEntities);
        SortedSet<Float> candidateHeights = new TreeSet<>();
        for (VoxelShape collision : collisions) {
            for (BoundingBox box : collision.getBoundingBoxes()) {
                addStepCandidate(candidateHeights, box.getMinY() - groundedBox.getMinY(), maxStepHeight, clippedMovement.getY());
                addStepCandidate(candidateHeights, box.getMaxY() - groundedBox.getMinY(), maxStepHeight, clippedMovement.getY());
            }
        }

        float clippedHorizontalDistance = horizontalDistanceSquared(clippedMovement);
        for (float candidateHeight : candidateHeights) {
            Vector3f stepped = CloudVoxelShapes.collide(groundedBox, collisions, Vector3f.from(movement.getX(), candidateHeight, movement.getZ()));
            if (horizontalDistanceSquared(stepped) > clippedHorizontalDistance) {
                return stepped.sub(0, boundingBox.getMinY() - groundedBox.getMinY(), 0);
            }
        }

        return clippedMovement;
    }

    public List<VoxelShape> collectCollisions(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.collectCollisions(entity, boundingBox, CollisionContext.of(entity));
    }

    private List<VoxelShape> collectCollisions(@Nullable Entity entity, BoundingBox boundingBox, CollisionContext context) {
        return this.collectCollisions(entity, boundingBox, context, true);
    }

    private List<VoxelShape> collectCollisions(@Nullable Entity entity, BoundingBox boundingBox, CollisionContext context, boolean includeEntities) {
        List<VoxelShape> entityCollisions = includeEntities ? this.getEntityCollisions(entity, boundingBox) : List.of();
        List<VoxelShape> collisions = new ArrayList<>(entityCollisions.size() + 1);
        collisions.addAll(entityCollisions);
        for (VoxelShape blockCollision : this.getBlockCollisions(context, boundingBox)) {
            collisions.add(blockCollision);
        }

        return List.copyOf(collisions);
    }

    private Iterable<VoxelShape> getBlockCollisions(CollisionContext context, BoundingBox boundingBox) {
        return () -> new BlockCollisionIterator(context, boundingBox, false);
    }

    private boolean scanBlockCollisions(@Nullable Entity entity, BoundingBox boundingBox, Predicate<VoxelShape> consumer) {
        for (VoxelShape shape : this.getBlockCollisions(entity, boundingBox)) {
            if (consumer.test(shape)) {
                return true;
            }
        }

        return false;
    }

    private Iterable<BlockPosition> intersectingBlockPositions(BoundingBox boundingBox) {
        int minX = GenericMath.floor(boundingBox.getMinX() - COLLISION_EPSILON) - 1;
        int minY = GenericMath.floor(boundingBox.getMinY() - COLLISION_EPSILON) - 1;
        int minZ = GenericMath.floor(boundingBox.getMinZ() - COLLISION_EPSILON) - 1;
        int maxX = GenericMath.floor(boundingBox.getMaxX() + COLLISION_EPSILON) + 1;
        int maxY = GenericMath.floor(boundingBox.getMaxY() + COLLISION_EPSILON) + 1;
        int maxZ = GenericMath.floor(boundingBox.getMaxZ() + COLLISION_EPSILON) + 1;
        return () -> new BlockPositionIterator(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static int compareBlockPosition(BlockPosition position, @Nullable Vector3i other) {
        if (other == null) {
            return 1;
        }

        if (position.y() != other.getY()) {
            return Integer.compare(position.y(), other.getY());
        }

        if (position.z() != other.getZ()) {
            return Integer.compare(position.z(), other.getZ());
        }

        return Integer.compare(position.x(), other.getX());
    }

    private static void addStepCandidate(Set<Float> candidates, float height, float maxStepHeight, float skippedHeight) {
        if (height >= 0 && height <= maxStepHeight && height != skippedHeight) {
            candidates.add(height);
        }
    }

    private static float horizontalDistanceSquared(Vector3f movement) {
        return movement.getX() * movement.getX() + movement.getZ() * movement.getZ();
    }

    private static boolean intersectsUnitBlock(BoundingBox boundingBox, int x, int y, int z) {
        return boundingBox.getMaxX() > x
                && boundingBox.getMinX() < x + 1
                && boundingBox.getMaxY() > y
                && boundingBox.getMinY() < y + 1
                && boundingBox.getMaxZ() > z
                && boundingBox.getMinZ() < z + 1;
    }

    private record BlockPosition(int x, int y, int z) {
    }

    private static final class BlockPositionIterator implements Iterator<BlockPosition> {
        private final int minX;
        private final int minY;
        private final int maxX;
        private final int maxY;
        private final int maxZ;
        private int x;
        private int y;
        private int z;
        private boolean hasNext;

        private BlockPositionIterator(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
            this.x = minX;
            this.y = minY;
            this.z = minZ;
            this.hasNext = minX <= maxX && minY <= maxY && minZ <= maxZ;
        }

        @Override
        public boolean hasNext() {
            return this.hasNext;
        }

        @Override
        public BlockPosition next() {
            if (!this.hasNext) {
                throw new NoSuchElementException();
            }

            BlockPosition position = new BlockPosition(this.x, this.y, this.z);
            this.advance();
            return position;
        }

        private void advance() {
            if (this.y < this.maxY) {
                this.y++;
                return;
            }
            this.y = this.minY;

            if (this.x < this.maxX) {
                this.x++;
                return;
            }
            this.x = this.minX;

            if (this.z < this.maxZ) {
                this.z++;
                return;
            }
            this.hasNext = false;
        }
    }

    private final class BlockCollisionIterator implements Iterator<VoxelShape> {
        private final CollisionContext context;
        private final BoundingBox boundingBox;
        private final Iterator<BlockPosition> positions;
        private final boolean suffocatingOnly;
        private VoxelShape next;

        private BlockCollisionIterator(@Nullable Entity entity, BoundingBox boundingBox, boolean suffocatingOnly) {
            this(CollisionContext.of(entity), boundingBox, suffocatingOnly);
        }

        private BlockCollisionIterator(CollisionContext context, BoundingBox boundingBox, boolean suffocatingOnly) {
            this.context = context;
            this.boundingBox = boundingBox;
            this.positions = intersectingBlockPositions(boundingBox).iterator();
            this.suffocatingOnly = suffocatingOnly;
        }

        @Override
        public boolean hasNext() {
            if (this.next != null) {
                return true;
            }

            while (this.positions.hasNext()) {
                BlockPosition position = this.positions.next();
                VoxelShape shape = this.nextCollision(position);
                if (shape != null) {
                    this.next = shape;
                    return true;
                }
            }

            return false;
        }

        @Override
        public VoxelShape next() {
            if (!this.hasNext()) {
                throw new NoSuchElementException();
            }

            VoxelShape result = this.next;
            this.next = null;
            return result;
        }

        private @Nullable VoxelShape nextCollision(BlockPosition position) {
            Block block = level.getLoadedBlock(position.x(), position.y(), position.z());
            if (block == null) {
                return !this.suffocatingOnly && intersectsUnitBlock(this.boundingBox, position.x(), position.y(), position.z())
                        ? CloudVoxelShapes.block().move(position.x(), position.y(), position.z())
                        : null;
            }

            BlockState state = block.getState();
            if (this.suffocatingOnly && !block.requireComponent(BlockComponents.SUFFOCATING).execute(state)) {
                return null;
            }

            VoxelShape collisionShape = block.requireComponent(BlockComponents.GET_COLLISION_SHAPE)
                    .execute(state, BlockShapeContext.at(level, Vector3i.from(position.x(), position.y(), position.z())), this.context);
            return !collisionShape.isEmpty() && collisionShape.overlaps(this.boundingBox, position.x(), position.y(), position.z())
                    ? collisionShape.move(position.x(), position.y(), position.z())
                    : null;
        }
    }
}
