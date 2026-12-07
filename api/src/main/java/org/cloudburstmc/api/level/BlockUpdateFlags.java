package org.cloudburstmc.api.level;

import lombok.experimental.UtilityClass;

/**
 * Flags that select the side effects of a block change. Flags combine with bitwise or.
 */
@UtilityClass
public class BlockUpdateFlags {

    /**
     * Stores the state without notifying neighbors. Neighbor shapes are still updated.
     */
    public static final int NONE = 0;

    /**
     * Notifies the six neighbors that the block changed, and nearby comparators when the new
     * state has an analog output.
     */
    public static final int NEIGHBORS = 1;

    /**
     * Does not send the change to viewers. Neighbor shapes changed as a result are still sent.
     */
    public static final int SKIP_CLIENT_SYNC = 2;

    /**
     * Sends the change to viewers immediately instead of with the next batch.
     */
    public static final int IMMEDIATE = 8;

    /**
     * Skips shape updates of the neighbors.
     */
    public static final int KNOWN_SHAPE = 16;

    /**
     * Removes blocks that lose their support without dropping their loot.
     */
    public static final int SUPPRESS_DROPS = 32;

    /**
     * Marks the change as made by a moving piston.
     */
    public static final int MOVED_BY_PISTON = 64;

    /**
     * Skips the side effects of removing the old block entity, such as dropping its contents.
     */
    public static final int SKIP_BLOCK_ENTITY_SIDE_EFFECTS = 256;

    /**
     * Skips the placement callback of the new state.
     */
    public static final int SKIP_ON_PLACE = 512;

    /**
     * The flags of an ordinary change: neighbors are notified and neighbor shapes are updated.
     */
    public static final int DEFAULT = NEIGHBORS;

    /**
     * Stores the state with no side effects on neighbors or block entities.
     */
    public static final int SKIP_ALL_SIDE_EFFECTS = KNOWN_SHAPE | SUPPRESS_DROPS | SKIP_BLOCK_ENTITY_SIDE_EFFECTS | SKIP_ON_PLACE;

    /**
     * Checks whether a flag is set.
     *
     * @param flags the combined flags
     * @param flag  the flag to check
     * @return whether every bit of {@code flag} is set in {@code flags}
     */
    public static boolean has(int flags, int flag) {
        return (flags & flag) == flag;
    }
}
