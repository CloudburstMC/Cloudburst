package org.cloudburstmc.api.util.data;

import org.cloudburstmc.api.util.Direction;

public enum CrafterOrientation {
    DOWN_EAST,
    DOWN_NORTH,
    DOWN_SOUTH,
    DOWN_WEST,
    UP_EAST,
    UP_NORTH,
    UP_SOUTH,
    UP_WEST,
    WEST_UP,
    EAST_UP,
    NORTH_UP,
    SOUTH_UP;

    /**
     * Returns the direction the crafter's front faces.
     */
    public Direction front() {
        return Direction.valueOf(this.name().substring(0, this.name().indexOf('_')));
    }

    /**
     * Returns the direction the crafter's top faces.
     */
    public Direction top() {
        return Direction.valueOf(this.name().substring(this.name().indexOf('_') + 1));
    }

    /**
     * Finds the orientation with a front and a top.
     *
     * @param front the direction the front faces
     * @param top   the direction the top faces
     * @return the orientation
     */
    public static CrafterOrientation of(Direction front, Direction top) {
        return valueOf(front.name() + "_" + top.name());
    }
}
