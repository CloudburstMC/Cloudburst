package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;

import static java.util.Objects.requireNonNull;

/**
 * Called before player movement is accepted. Cancellation returns the player to {@link #getFrom()}.
 * Teleports fire {@link PlayerTeleportEvent} instead.
 */
public class PlayerMoveEvent extends CancellablePlayerEvent {

    private Location from;
    private Location to;

    /**
     * @param player the moving player
     * @param from   the movement's starting location
     * @param to     the proposed destination
     */
    public PlayerMoveEvent(Player player, Location from, Location to) {
        super(requireNonNull(player, "player"));
        this.from = requireNonNull(from, "from");
        this.to = requireNonNull(to, "to");
    }

    /**
     * @return the movement's starting location
     */
    public Location getFrom() {
        return from;
    }

    /**
     * Changes the starting location, which is used when movement is canceled.
     *
     * @param from the starting location
     */
    public void setFrom(Location from) {
        this.from = requireNonNull(from, "from");
    }

    /**
     * @return the proposed destination
     */
    public Location getTo() {
        return to;
    }

    /**
     * Changes the movement's destination.
     *
     * @param to the new destination
     */
    public void setTo(Location to) {
        this.to = requireNonNull(to, "to");
    }

    /**
     * @return whether position or level changed
     */
    public boolean hasChangedPosition() {
        return this.from.getLevel() != this.to.getLevel() || this.hasExplicitlyChangedPosition();
    }

    /**
     * @return whether coordinates changed, ignoring the level
     */
    public boolean hasExplicitlyChangedPosition() {
        return !this.from.getPosition().equals(this.to.getPosition());
    }

    /**
     * @return whether block coordinates or level changed
     */
    public boolean hasChangedBlock() {
        return this.from.getLevel() != this.to.getLevel() || this.hasExplicitlyChangedBlock();
    }

    /**
     * @return whether block coordinates changed, ignoring the level
     */
    public boolean hasExplicitlyChangedBlock() {
        return !this.from.getPosition().floor().equals(this.to.getPosition().floor());
    }

    /**
     * @return whether yaw or pitch changed
     */
    public boolean hasChangedOrientation() {
        return this.from.getYaw() != this.to.getYaw() || this.from.getPitch() != this.to.getPitch();
    }
}
