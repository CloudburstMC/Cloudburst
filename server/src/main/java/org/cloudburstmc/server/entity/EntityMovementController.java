package org.cloudburstmc.server.entity;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.MovementType;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

@UtilityClass
public class EntityMovementController {

    private static final float CLIMB_ASCENT_SPEED = 0.2f;
    private static final float CLIMB_SLIDE_SPEED = 0.15f;

    public static void move(CloudEntity entity, MovementType type, float dx, float dy, float dz) {
        if (dx == 0 && dz == 0 && dy == 0) {
            if (type == MovementType.PLAYER) {
                if (entity.noPhysics) {
                    entity.updateCollisionContact(false, false, null);
                } else {
                    entity.updatePlayerMovementContact(new EntityMovementResult(Vector3f.ZERO, Vector3f.ZERO));
                }
            }

            return;
        }

        if (type == MovementType.PISTON && !entity.noPhysics) {
            Vector3f limited = entity.limitPistonMovement(Vector3f.from(dx, dy, dz));
            if (limited.equals(Vector3f.ZERO)) {
                return;
            }

            dx = limited.getX();
            dy = limited.getY();
            dz = limited.getZ();
        }

        Vector3f movement = applyStuckSpeed(entity, type, Vector3f.from(dx, dy, dz));
        dx = movement.getX();
        dy = movement.getY();
        dz = movement.getZ();

        if (entity.noPhysics) {
            moveWithoutPhysics(entity, type, dx, dy, dz);
            return;
        }

        Vector3f requestedMovement = Vector3f.from(dx, dy, dz);
        boolean climbsWithServerMotion = type == MovementType.SELF && entity instanceof CloudLivingEntity living && !entity.isPlayer && living.isClimbing();
        if (climbsWithServerMotion) {
            requestedMovement = clampClimbingMotion(requestedMovement);
            entity.motion = requestedMovement;
            entity.resetFallDistance();
        }

        BoundingBox previousBox = entity.boundingBox;
        Vector3f resolvedMovement = collide(entity, type, requestedMovement);
        EntityMovementResult movementResult = new EntityMovementResult(requestedMovement, resolvedMovement);

        if (resolvedMovement.getX() != 0 || resolvedMovement.getY() != 0 || resolvedMovement.getZ() != 0) {
            entity.boundingBox = entity.boundingBox.move(resolvedMovement);
        }

        syncPositionFromBox(entity);
        entity.checkChunks();
        entity.recordMovement(previousBox, entity.boundingBox);
        applyCollisionState(entity, type, movementResult);
        stopBlockedMotion(entity, type, movementResult);

        if (type != MovementType.PLAYER) {
            if (entity instanceof CloudLivingEntity living && living.isClimbing()) {
                entity.resetFallDistance();
                if (climbsWithServerMotion && movementResult.collidedHorizontally()) {
                    entity.motion = Vector3f.from(entity.motion.getX(), CLIMB_ASCENT_SPEED, entity.motion.getZ());
                }
            } else {
                entity.updateFallState(entity.isOnGround());
            }
        }

        if (!entity.isClosed()) {
            entity.applyMovementEmission(resolvedMovement);
        }

        if (type != MovementType.PLAYER && entity instanceof CloudEquippedLivingEntity equipped) {
            equipped.updateEnchantmentLocationEffects();
        }

        synchronizeForcedMovement(entity, type, previousBox);
    }

    private static Vector3f clampClimbingMotion(Vector3f movement) {
        return Vector3f.from(
                Math.clamp(movement.getX(), -CLIMB_SLIDE_SPEED, CLIMB_SLIDE_SPEED),
                Math.max(movement.getY(), -CLIMB_SLIDE_SPEED),
                Math.clamp(movement.getZ(), -CLIMB_SLIDE_SPEED, CLIMB_SLIDE_SPEED)
        );
    }

    private static void synchronizeForcedMovement(CloudEntity entity, MovementType type, BoundingBox previousBox) {
        if (type != MovementType.SELF
                && type != MovementType.PLAYER
                && !previousBox.equals(entity.boundingBox)) {
            entity.sendAuthoritativeDisplacement();
        }
    }

    private static Vector3f applyStuckSpeed(CloudEntity entity, MovementType type, Vector3f movement) {
        if (entity.noPhysics || entity.stuckSpeedMultiplier.length() <= CloudVoxelShapes.EPSILON) {
            return movement;
        }

        Vector3f result = movement;
        if (type != MovementType.PISTON) {
            result = Vector3f.from(
                    movement.getX() * entity.stuckSpeedMultiplier.getX(),
                    movement.getY() * entity.stuckSpeedMultiplier.getY(),
                    movement.getZ() * entity.stuckSpeedMultiplier.getZ()
            );
        }

        entity.stuckSpeedMultiplier = Vector3f.ZERO;
        entity.motion = Vector3f.ZERO;
        return result;
    }

    private static void moveWithoutPhysics(CloudEntity entity, MovementType type, float dx, float dy, float dz) {
        BoundingBox previousBox = entity.boundingBox;
        entity.boundingBox = entity.boundingBox.move(dx, dy, dz);
        syncPositionFromBox(entity);
        entity.checkChunks();

        entity.updateCollisionContact(false, false, Vector3f.from(dx, dy, dz));
        entity.recordMovement(previousBox, entity.boundingBox);
        synchronizeForcedMovement(entity, type, previousBox);
    }

    private static Vector3f collide(CloudEntity entity, MovementType type, Vector3f movement) {
        boolean includeEntityCollisions = entity.hasMovementEntityCollisions();
        if (type == MovementType.PISTON) {
            return entity.level.collideBoundingBox(entity, movement, entity.boundingBox, includeEntityCollisions);
        }

        BoundingBox originalBox = entity.boundingBox;
        Vector3f clipped = entity.level.collideBoundingBox(entity, movement, originalBox, includeEntityCollisions);
        boolean xCollision = movement.getX() != clipped.getX();
        boolean yCollision = movement.getY() != clipped.getY();
        boolean zCollision = movement.getZ() != clipped.getZ();
        boolean onGroundAfterCollision = entity.isOnGround() || yCollision && movement.getY() < 0;

        if (entity.getStepHeight() <= 0 || !onGroundAfterCollision || (!xCollision && !zCollision)) {
            return clipped;
        }

        Vector3f stepped = entity.level.collideWithStep(entity, movement, clipped, originalBox, entity.getStepHeight(), includeEntityCollisions);
        if (stepped.equals(clipped)) {
            return clipped;
        }

        return stepped;
    }

    private static void applyCollisionState(CloudEntity entity, MovementType type, EntityMovementResult movementResult) {
        if (type == MovementType.PLAYER) {
            entity.updatePlayerMovementContact(movementResult);
            return;
        }

        entity.updateCollisionContact(
                movementResult.collidedHorizontally(),
                movementResult.collidedBelow(),
                movementResult.resolvedMovement()
        );
    }

    private static void stopBlockedMotion(CloudEntity entity, MovementType type, EntityMovementResult movementResult) {
        if (movementResult.requestedMovement().getX() != movementResult.resolvedMovement().getX()) {
            entity.motion = Vector3f.from(0, entity.motion.getY(), entity.motion.getZ());
        }

        if (movementResult.requestedMovement().getY() != movementResult.resolvedMovement().getY()) {
            float rebound = 0;
            if (type == MovementType.SELF && movementResult.collidedBelow()) {
                Block block = entity.level.getBlock(entity.getLandingBlockPosition());
                rebound = BlockBounce.rebound(
                        entity.motion.getY(), movementResult.resolvedMovement().getY(),
                        entity.getGravity(), 1 - entity.getDrag(), BlockBounce.restitution(block, entity)
                );

                if (rebound > 0) {
                    block.requireComponent(BlockComponents.ON_BOUNCE).execute(block, entity, entity.getFallDistance());
                    entity.level.sendGameEvent(GameEvents.BOUNCE, entity.getPosition(), GameEventContext.of(entity, block.getState()));
                }
            }

            entity.motion = Vector3f.from(entity.motion.getX(), rebound, entity.motion.getZ());
        }

        if (movementResult.requestedMovement().getZ() != movementResult.resolvedMovement().getZ()) {
            entity.motion = Vector3f.from(entity.motion.getX(), entity.motion.getY(), 0);
        }
    }

    private static void syncPositionFromBox(CloudEntity entity) {
        entity.position = Vector3f.from(
                (entity.boundingBox.getMinX() + entity.boundingBox.getMaxX()) / 2,
                entity.boundingBox.getMinY(),
                (entity.boundingBox.getMinZ() + entity.boundingBox.getMaxZ()) / 2
        );
    }

}
