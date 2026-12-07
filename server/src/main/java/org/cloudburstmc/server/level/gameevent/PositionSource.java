package org.cloudburstmc.server.level.gameevent;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.Optional;

/**
 * Where a game event listener is, which may move with an entity.
 */
public interface PositionSource {

    /**
     * Returns the current position of the listener.
     *
     * @param level the level of the listener
     * @return the position, or empty when the listener has none right now
     */
    Optional<Vector3f> getPosition(CloudLevel level);
}
