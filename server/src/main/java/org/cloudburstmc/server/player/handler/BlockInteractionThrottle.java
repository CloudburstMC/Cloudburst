package org.cloudburstmc.server.player.handler;

import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.concurrent.TimeUnit;

/**
 * Limits repeated block interactions. A failed attempt can be retried after the player moves.
 */
public class BlockInteractionThrottle {

    private static final long REPEAT_INTERVAL = TimeUnit.MILLISECONDS.toNanos(110);

    private Target target;
    private Vector3f playerPosition;
    private long attemptedAt;
    private boolean handled;

    public boolean tryBegin(Vector3i position, Direction face, Vector3f playerPosition, long now) {
        Target requested = new Target(position, face);
        if (requested.equals(this.target) && now - this.attemptedAt < REPEAT_INTERVAL && (this.handled || playerPosition.equals(this.playerPosition))) {
            return false;
        }

        this.target = requested;
        this.playerPosition = playerPosition;
        this.attemptedAt = now;
        this.handled = false;
        return true;
    }

    public void markHandled() {
        this.handled = true;
    }

    public void reset() {
        this.target = null;
    }

    private record Target(Vector3i position, Direction face) {
    }
}
