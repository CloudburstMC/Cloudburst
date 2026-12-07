package org.cloudburstmc.server.level.gameevent;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.Optional;

/**
 * The center of a fixed block.
 *
 * @param position the block position
 */
public record BlockPositionSource(Vector3i position) implements PositionSource {

    @Override
    public Optional<Vector3f> getPosition(CloudLevel level) {
        return Optional.of(this.position.toFloat().add(0.5f, 0.5f, 0.5f));
    }
}
