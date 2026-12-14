package org.cloudburstmc.api.event;

/**
 * Controls whether an event uses its normal rules or an explicit override.
 */
public enum EventResult {
    /**
     * Allow the action regardless of its normal rule outcome.
     */
    ALLOW,
    /**
     * Apply the normal rules.
     */
    DEFAULT,
    /**
     * Prevent the action.
     */
    DENY
}
