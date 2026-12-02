package org.cloudburstmc.server.player.handler;

import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.concurrent.TimeUnit;

/**
 * Ignores repeated interactions with the same block face within a short interval.
 * A different block or face is accepted at once. Times must come from a monotonic clock.
 */
public class BlockInteractionThrottle {

    private static final long REPEAT_INTERVAL = TimeUnit.MILLISECONDS.toNanos(110);

    private Target previousTarget;
    private long acceptedAt;

    public boolean tryAcquire(Vector3i position, Direction face, long now) {
        Target target = new Target(position, face);
        boolean repeatedTarget = target.equals(previousTarget);
        previousTarget = target;

        if (repeatedTarget && now - acceptedAt < REPEAT_INTERVAL) {
            return false;
        }

        acceptedAt = now;
        return true;
    }

    public void reset() {
        previousTarget = null;
    }

    private record Target(Vector3i position, Direction face) {
    }
}
