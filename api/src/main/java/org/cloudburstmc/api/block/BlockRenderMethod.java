package org.cloudburstmc.api.block;

/**
 * How a custom block material is drawn.
 */
public enum BlockRenderMethod {
    /**
     * Solid, without transparency.
     */
    OPAQUE,
    /**
     * Solid, with back faces drawn.
     */
    DOUBLE_SIDED,
    /**
     * Partially transparent, for glass-like textures.
     */
    BLEND,
    /**
     * Fully transparent pixels are cut out, with back faces drawn.
     */
    ALPHA_TEST,
    /**
     * Fully transparent pixels are cut out, without back faces.
     */
    ALPHA_TEST_SINGLE_SIDED,
    /**
     * Like {@link #ALPHA_TEST} up close and {@link #OPAQUE} at a distance.
     */
    ALPHA_TEST_TO_OPAQUE,
    /**
     * Like {@link #ALPHA_TEST_SINGLE_SIDED} up close and {@link #OPAQUE} at a distance.
     */
    ALPHA_TEST_SINGLE_SIDED_TO_OPAQUE,
    /**
     * Like {@link #BLEND} up close and {@link #OPAQUE} at a distance.
     */
    BLEND_TO_OPAQUE
}
