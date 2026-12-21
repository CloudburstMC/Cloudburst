package org.cloudburstmc.api.level;

import lombok.experimental.UtilityClass;

/**
 * Flags that select the side effects of a block change. Flags combine with bitwise or.
 */
@UtilityClass
public class BlockUpdateFlags {

    /**
     * Stores the state without notifying neighbors or viewers. Neighbor shapes are still updated.
     */
    public static final int NONE = 0;

    /**
     * Notifies the six neighbors that the block changed, and nearby comparators when the new
     * state has an analog output.
     */
    public static final int NEIGHBORS = 1;

    /**
     * Sends the change to viewers.
     */
    public static final int CLIENTS = 2;

    /**
     * Sends the change to viewers immediately instead of with the next batch. Requires {@link #CLIENTS}.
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
     * Skips shape updates whose target is redstone wire.
     */
    public static final int SKIP_SHAPE_UPDATE_ON_WIRE = 128;

    /**
     * Skips the side effects of removing the old block entity, such as dropping its contents.
     */
    public static final int SKIP_BLOCK_ENTITY_SIDE_EFFECTS = 256;

    /**
     * Skips placement callbacks, including state and liquid change callbacks of the new block.
     */
    public static final int SKIP_ON_PLACE = 512;

    /**
     * Notifies neighbors and viewers and updates neighbor shapes.
     */
    public static final int DEFAULT = NEIGHBORS | CLIENTS;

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
