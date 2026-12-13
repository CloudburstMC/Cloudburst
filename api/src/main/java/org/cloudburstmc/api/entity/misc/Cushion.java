package org.cloudburstmc.api.entity.misc;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.util.data.DyeColor;

/**
 * A colored seat attached to the surface beneath it.
 */
public interface Cushion extends Entity {

    /**
     * Returns the cushion's color.
     *
     * @return cushion color
     */
    DyeColor getColor();

    /**
     * Changes the cushion's color and the item it drops when broken.
     *
     * @param color the new color
     */
    void setColor(DyeColor color);
}
