package org.cloudburstmc.server.level.gameevent.vibration;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

/**
 * Something that hears vibrations, such as a sculk sensor.
 */
public interface VibrationSystem {

    /**
     * Returns the vibration state of the listener.
     *
     * @return the vibration state
     */
    VibrationData getVibrationData();

    /**
     * Returns how the listener reacts to vibrations.
     *
     * @return the vibration user
     */
    VibrationUser getVibrationUser();

    /**
     * Returns the redstone signal for a vibration that traveled a distance, falling from {@code 15}
     * next to the listener to {@code 1} at the edge of its radius.
     *
     * @param distance       the distance traveled
     * @param listenerRadius the radius of the listener
     * @return the signal from {@code 1} to {@code 15}
     */
    static int getRedstoneStrengthForDistance(float distance, int listenerRadius) {
        double powerScale = 15.0 / listenerRadius;
        return Math.max(1, 15 - (int) Math.floor(powerScale * distance));
    }

    /**
     * Returns the block that contains a position.
     *
     * @param position the position
     * @return the block position
     */
    static Vector3i blockPosition(Vector3f position) {
        return Vector3i.from(position.getFloorX(), position.getFloorY(), position.getFloorZ());
    }
}
