package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.player.Player;

/**
 * A player event that listeners can cancel.
 */
public abstract class CancellablePlayerEvent extends PlayerEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellablePlayerEvent(Player player) {
        super(player);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
