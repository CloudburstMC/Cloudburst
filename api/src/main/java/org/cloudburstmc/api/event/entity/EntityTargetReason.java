package org.cloudburstmc.api.event.entity;

/**
 * Reasons why an entity selects or forgets a target.
 */
public enum EntityTargetReason {
    /**
     * Selects the nearest eligible entity.
     */
    CLOSEST_ENTITY,
    /**
     * Selects the nearest eligible player.
     */
    CLOSEST_PLAYER,
    /**
     * Selects an entity after colliding with it.
     */
    COLLISION,
    /**
     * Changes the target through a plugin call.
     */
    CUSTOM,
    /**
     * Selects a threat while defending a village.
     */
    DEFEND_VILLAGE,
    /**
     * Follows another raider's choice of target.
     */
    FOLLOW_LEADER,
    /**
     * Forgets a target without a more specific reason.
     */
    FORGOT_TARGET,
    /**
     * Selects an entity attacked by the owner.
     */
    OWNER_ATTACKED_TARGET,
    /**
     * Selects a target at random.
     */
    RANDOM_TARGET,
    /**
     * Adopts the target of the entity that summoned reinforcements.
     */
    REINFORCEMENT_TARGET,
    /**
     * Retaliates against an attacker.
     */
    TARGET_ATTACKED_ENTITY,
    /**
     * Retaliates against an attacker of a nearby ally.
     */
    TARGET_ATTACKED_NEARBY_ENTITY,
    /**
     * Defends the owner against an attacker.
     */
    TARGET_ATTACKED_OWNER,
    /**
     * Forgets a target that died.
     */
    TARGET_DIED,
    /**
     * Forgets a target that is no longer eligible.
     */
    TARGET_INVALID,
    /**
     * Forgets a target that moved to another level.
     */
    TARGET_OTHER_LEVEL,
    /**
     * Follows an entity holding a desired item.
     */
    TEMPT,
    /**
     * No specific reason is available.
     */
    UNKNOWN
}
