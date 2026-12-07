package org.cloudburstmc.server.block.util;

/**
 * Which entities press a plate.
 */
public enum PressurePlateSensitivity {
    /**
     * Every entity, including items and projectiles.
     */
    EVERYTHING,
    /**
     * Only living entities.
     */
    MOBS
}
