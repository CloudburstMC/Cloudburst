package org.cloudburstmc.api.block.bed;

/**
 * A problem preventing both sleeping and setting a respawn point.
 */
public enum BedEnterProblem {
    /**
     * Using the bed would cause an explosion.
     */
    EXPLOSION,
    /**
     * A nearby entity prevents resting.
     */
    NOT_SAFE,
    /**
     * The space above the bed is obstructed.
     */
    OBSTRUCTED,
    /**
     * Another sleeper occupies the bed.
     */
    OCCUPIED,
    /**
     * The player cannot currently enter a bed.
     */
    OTHER,
    /**
     * Neither half of the bed is within reach.
     */
    TOO_FAR_AWAY
}
