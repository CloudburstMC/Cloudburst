package org.cloudburstmc.api.player;

/**
 * An input a player can be denied with {@link Player#setInputPermission}. A denied input is ignored by the client and
 * refused by the server. Denying movement inputs does not hold the player in place, so gravity and knockback still
 * move them.
 */
public enum InputPermission {
    /**
     * Turning the camera.
     */
    CAMERA,
    /**
     * Walking in any direction, jumping and sneaking.
     */
    MOVEMENT,
    /**
     * Walking in any direction. Denying {@link #MOVEMENT} also denies this.
     */
    LATERAL_MOVEMENT,
    /**
     * Sneaking. Denying {@link #MOVEMENT} also denies this.
     */
    SNEAK,
    /**
     * Jumping. Denying {@link #MOVEMENT} also denies this.
     */
    JUMP,
    /**
     * Getting on a vehicle or another mount.
     */
    MOUNT,
    /**
     * Getting off a vehicle or another mount.
     */
    DISMOUNT,
    /**
     * Walking forward. Denying {@link #LATERAL_MOVEMENT} or {@link #MOVEMENT} also denies this.
     */
    MOVE_FORWARD,
    /**
     * Walking backward. Denying {@link #LATERAL_MOVEMENT} or {@link #MOVEMENT} also denies this.
     */
    MOVE_BACKWARD,
    /**
     * Walking left. Denying {@link #LATERAL_MOVEMENT} or {@link #MOVEMENT} also denies this.
     */
    MOVE_LEFT,
    /**
     * Walking right. Denying {@link #LATERAL_MOVEMENT} or {@link #MOVEMENT} also denies this.
     */
    MOVE_RIGHT
}
