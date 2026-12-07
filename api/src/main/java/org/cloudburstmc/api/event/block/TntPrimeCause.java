package org.cloudburstmc.api.event.block;

/**
 * How a TNT block was primed.
 */
public enum TntPrimeCause {
    /**
     * Fire burned the block.
     */
    FIRE,
    /**
     * A redstone signal reached the block.
     */
    REDSTONE,
    /**
     * A player lit the block with an item.
     */
    PLAYER,
    /**
     * An explosion hit the block.
     */
    EXPLOSION,
    /**
     * A burning projectile hit the block.
     */
    PROJECTILE,
    /**
     * A player broke an unstable block.
     */
    BLOCK_BREAK,
    /**
     * A dispenser lit the block.
     */
    DISPENSER
}
