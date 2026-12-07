package org.cloudburstmc.server.entity;

import org.cloudburstmc.math.vector.Vector3f;

import java.util.Arrays;

/**
 * Caps how far pistons move one entity along each axis within a tick.
 */
public class PistonMovementLimit {

    private static final float MIN_MOVEMENT_SQUARED = 1.0E-7f;
    private static final float MIN_AXIS_MOVEMENT = 1.0E-5f;
    private static final float MAX_MOVEMENT_PER_TICK = 0.51f;

    private final float[] deltas = new float[3];
    private long gameTime;

    /**
     * Limits a piston movement to what is left of this tick's allowance. Only the first moving
     * axis is kept.
     *
     * @param movement the requested movement
     * @param gameTime the current game time
     * @return the allowed movement, or zero when too little is left
     */
    public Vector3f limit(Vector3f movement, long gameTime) {
        if (movement.lengthSquared() <= MIN_MOVEMENT_SQUARED) {
            return movement;
        }

        if (gameTime != this.gameTime) {
            Arrays.fill(this.deltas, 0);
            this.gameTime = gameTime;
        }

        if (movement.getX() != 0) {
            float x = this.restrict(0, movement.getX());
            return Math.abs(x) <= MIN_AXIS_MOVEMENT ? Vector3f.ZERO : Vector3f.from(x, 0, 0);
        }

        if (movement.getY() != 0) {
            float y = this.restrict(1, movement.getY());
            return Math.abs(y) <= MIN_AXIS_MOVEMENT ? Vector3f.ZERO : Vector3f.from(0, y, 0);
        }

        if (movement.getZ() != 0) {
            float z = this.restrict(2, movement.getZ());
            return Math.abs(z) <= MIN_AXIS_MOVEMENT ? Vector3f.ZERO : Vector3f.from(0, 0, z);
        }

        return Vector3f.ZERO;
    }

    private float restrict(int axis, float amount) {
        float total = Math.clamp(amount + this.deltas[axis], -MAX_MOVEMENT_PER_TICK, MAX_MOVEMENT_PER_TICK);
        float allowed = total - this.deltas[axis];
        this.deltas[axis] = total;
        return allowed;
    }
}
