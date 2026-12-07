package org.cloudburstmc.server.level.gameevent;

/**
 * When a game event listener is notified relative to the other listeners of the same event.
 */
public enum DeliveryMode {
    /**
     * Notified while the listeners are visited.
     */
    UNSPECIFIED,
    /**
     * Notified after the visit, nearest listener first.
     */
    BY_DISTANCE
}
