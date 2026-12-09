package org.cloudburstmc.api.level;

/**
 * Visual and sound effects produced by a block state.
 */
public enum BlockEffect {
    /**
     * Breaking particles and the block's breaking sound.
     */
    BREAK,
    /**
     * Breaking particles without sound.
     */
    BREAK_PARTICLES,
    /**
     * The block's cracking sound without particles.
     */
    CRACK,
    /**
     * Breaking particles and the block's cracking sound.
     */
    CRACK_WITH_PARTICLES
}
