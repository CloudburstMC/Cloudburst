package org.cloudburstmc.api.block.bed;

/**
 * The outcome of a rule controlling sleeping or respawn changes.
 */
public enum BedRuleResult {
    /**
     * The action is permitted.
     */
    ALLOWED,
    /**
     * The bed or level does not permit this action.
     */
    NEVER,
    /**
     * The action requires night or a thunderstorm.
     */
    TOO_MUCH_LIGHT
}
