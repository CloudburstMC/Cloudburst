package org.cloudburstmc.server.entity;

/**
 * The highest point of a fall, used to measure how far an entity has fallen.
 */
public record FallTrajectory(float peak) {

    public FallTrajectory advance(float height) {
        return new FallTrajectory(Math.max(this.peak, height));
    }

    public FallTrajectory translated(float displacement) {
        return new FallTrajectory(this.peak + displacement);
    }

    public float distanceTo(float height) {
        return Math.max(0, this.peak - height);
    }
}
