package org.cloudburstmc.api.level;

/**
 * Orders scheduled block updates that are due in the same tick. Higher priorities run first,
 * then updates run in the order they were scheduled.
 */
public enum TickPriority {
    EXTREMELY_HIGH,
    VERY_HIGH,
    HIGH,
    NORMAL,
    LOW,
    VERY_LOW,
    EXTREMELY_LOW
}
