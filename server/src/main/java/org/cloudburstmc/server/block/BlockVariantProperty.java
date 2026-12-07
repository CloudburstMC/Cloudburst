package org.cloudburstmc.server.block;

/**
 * What the on variant of a block means.
 */
public enum BlockVariantProperty {
    /**
     * The on variant gives off light, such as a lit redstone torch or furnace.
     */
    LIT,
    /**
     * The on variant is powered, such as a powered repeater.
     */
    POWERED,
    /**
     * The on variant works the other way round, such as an inverted daylight detector.
     */
    INVERTED
}
