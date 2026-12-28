package org.cloudburstmc.api.block.component;

/**
 * Outcome of using a block.
 */
public enum UseResult {
    /**
     * The block handled the interaction. Skip further item use or placement.
     */
    CONSUME,
    /**
     * The interaction was rejected. Correct the client's prediction.
     */
    DENIED,
    /**
     * The block ignored the interaction, so the held item is used or placed as usual.
     */
    PASS
}
