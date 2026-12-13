package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Fired before a player is teleported.
 *
 * <p>For {@link TeleportCause#DISMOUNT}, the player has already left the ridden entity.
 * Cancelling the teleport keeps the player at {@link #getFrom()} without remounting them.
 */
public class PlayerTeleportEvent extends PlayerMoveEvent {

    private final TeleportCause cause;

    /**
     * Creates a player teleport event.
     *
     * @param player the player being teleported
     * @param from   the current location
     * @param to     the requested destination
     * @param cause  the cause of the teleport
     */
    public PlayerTeleportEvent(Player player, Location from, Location to, TeleportCause cause) {
        super(player, from, to);
        this.cause = Objects.requireNonNull(cause, "cause");
    }

    /**
     * Returns the cause of this teleport.
     *
     * @return the teleport cause
     */
    public TeleportCause getCause() {
        return cause;
    }
}
