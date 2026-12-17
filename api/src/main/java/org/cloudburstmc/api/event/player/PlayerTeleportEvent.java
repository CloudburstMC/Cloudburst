package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;

import static java.util.Objects.requireNonNull;

/**
 * Fired before a player is teleported.
 *
 * <p>Teleports are not movement: listeners of {@link PlayerMoveEvent} do not receive them.
 *
 * <p>For {@link TeleportCause#DISMOUNT}, the player has already left the ridden entity.
 * Cancelling the teleport keeps the player at {@link #getFrom()} without remounting them.
 */
public class PlayerTeleportEvent extends CancellablePlayerEvent {

    private final TeleportCause cause;
    private Location from;
    private Location to;

    /**
     * Creates a player teleport event.
     *
     * @param player the player being teleported
     * @param from   the current location
     * @param to     the requested destination
     * @param cause  the cause of the teleport
     */
    public PlayerTeleportEvent(Player player, Location from, Location to, TeleportCause cause) {
        super(requireNonNull(player, "player"));
        this.from = requireNonNull(from, "from");
        this.to = requireNonNull(to, "to");
        this.cause = requireNonNull(cause, "cause");
    }

    /**
     * @return the location the player is teleported from
     */
    public Location getFrom() {
        return this.from;
    }

    /**
     * Changes the starting location, which is where the player stays when the teleport is cancelled.
     *
     * @param from the starting location
     */
    public void setFrom(Location from) {
        this.from = requireNonNull(from, "from");
    }

    /**
     * @return the requested destination
     */
    public Location getTo() {
        return this.to;
    }

    /**
     * Changes the teleport's destination.
     *
     * @param to the new destination
     */
    public void setTo(Location to) {
        this.to = requireNonNull(to, "to");
    }

    /**
     * Returns the cause of this teleport.
     *
     * @return the teleport cause
     */
    public TeleportCause getCause() {
        return this.cause;
    }
}
