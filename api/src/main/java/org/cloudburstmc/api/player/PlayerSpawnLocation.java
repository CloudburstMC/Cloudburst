package org.cloudburstmc.api.player;

import org.cloudburstmc.math.vector.Vector3f;

import java.util.Objects;

/**
 * A spawn location in a named level.
 *
 * @param levelId  the non-blank level ID
 * @param position the finite world position
 * @param yaw      the finite horizontal rotation in degrees
 * @param pitch    the finite vertical rotation in degrees
 */
public record PlayerSpawnLocation(String levelId, Vector3f position, float yaw, float pitch) {

    public PlayerSpawnLocation {
        Objects.requireNonNull(levelId, "levelId");
        Objects.requireNonNull(position, "position");
        if (levelId.isBlank() || !Float.isFinite(position.getX()) || !Float.isFinite(position.getY()) || !Float.isFinite(position.getZ()) || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("Spawn location requires a level ID and a finite position and rotation");
        }
    }
}
