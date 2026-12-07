package org.cloudburstmc.api.block.component;

/**
 * Outcome of using a block.
 */
public enum UseResult {
    /**
     * The block handled the interaction, so the held item is not used or placed.
     */
    CONSUME,
    /**
     * The block ignored the interaction, so the held item is used or placed as usual.
     */
    PASS
}
