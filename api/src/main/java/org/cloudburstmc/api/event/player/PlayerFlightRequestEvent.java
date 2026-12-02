package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

import static java.util.Objects.requireNonNull;

/**
 * Fired when a player asks to start or stop flying. Cancelling keeps the current flight state.
 */
public class PlayerFlightRequestEvent extends CancellablePlayerEvent {

    private final boolean flying;
    private final boolean flightRequested;
    private final FlightRequestSource source;

    public PlayerFlightRequestEvent(Player player, boolean flying, boolean flightRequested, FlightRequestSource source) {
        super(requireNonNull(player, "player"));
        this.flying = flying;
        this.flightRequested = flightRequested;
        this.source = requireNonNull(source, "source");
    }

    /**
     * Returns whether the player was flying when the request arrived.
     */
    public boolean isFlying() {
        return this.flying;
    }

    /**
     * Returns whether the player asked to fly.
     */
    public boolean isFlightRequested() {
        return this.flightRequested;
    }

    public FlightRequestSource getSource() {
        return this.source;
    }
}
