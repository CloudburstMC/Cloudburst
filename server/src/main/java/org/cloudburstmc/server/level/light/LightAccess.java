package org.cloudburstmc.server.level.light;

import org.cloudburstmc.api.block.BlockState;

/**
 * Block and light access over the chunks one light task may use.
 * Coordinates are absolute block coordinates. Absent sections and out-of-height
 * positions read as air or zero. Writes outside available chunks or height limits are ignored.
 */
public interface LightAccess {

    /**
     * Returns the lowest accessible y.
     */
    int minHeight();

    /**
     * Returns one past the highest accessible y.
     */
    int maxHeight();

    /**
     * Returns the block-state cache used by this access.
     */
    LightStateCache states();

    /**
     * Returns whether the chunk containing these block coordinates is available.
     */
    boolean isLoaded(int x, int z);

    /**
     * Returns the primary-layer block state.
     */
    BlockState primary(int x, int y, int z);

    /**
     * Returns the secondary-layer block state.
     */
    BlockState secondary(int x, int y, int z);

    /**
     * Returns the current value of this access's light channel.
     */
    int light(int x, int y, int z);

    /**
     * Writes a value from 0 to 15 to this access's light channel.
     */
    void setLight(int x, int y, int z, int light);

    /**
     * Returns whether the 16-block-tall section containing these block coordinates holds only air in both layers.
     * Sections are counted up from {@link #minHeight()}. Absent sections, unavailable chunks and out-of-height
     * positions count as empty.
     */
    boolean isEmptySection(int x, int y, int z);

    /**
     * Writes a value from 0 to 15 to this access's light channel at every position of the section containing these
     * block coordinates, as {@link #setLight} would one position at a time.
     */
    void fillSection(int x, int y, int z, int light);

    /**
     * Returns whether a block in the section containing these block coordinates emits light. Absent sections,
     * unavailable chunks and out-of-height positions emit nothing.
     */
    boolean mayEmitLight(int x, int y, int z);

    /**
     * Returns whether every position of the section containing these block coordinates holds {@code light} in this
     * access's channel. Absent sections, unavailable chunks and out-of-height positions read as 0.
     */
    boolean isUniformLight(int x, int y, int z, int light);
}
