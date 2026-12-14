package org.cloudburstmc.api.event.entity;

/**
 * Why an entity is being replaced by one or more entities.
 */
public enum EntityTransformReason {
    /**
     * A zombie villager is being cured.
     */
    CURED,
    /**
     * A mob is converting after prolonged exposure to water.
     */
    DROWNED,
    /**
     * A mob is converting after prolonged exposure to powder snow.
     */
    FROZEN,
    /**
     * A villager is becoming a zombie villager.
     */
    INFECTION,
    /**
     * A lightning strike is transforming an entity.
     */
    LIGHTNING,
    /**
     * A tadpole is becoming a frog.
     */
    METAMORPHOSIS,
    /**
     * A piglin or hoglin is becoming zombified.
     */
    PIGLIN_ZOMBIFIED,
    /**
     * Shearing is replacing an entity.
     */
    SHEARED,
    /**
     * An entity is splitting into smaller entities.
     */
    SPLIT,
    /**
     * The transformation has no more specific reason.
     */
    UNKNOWN
}
