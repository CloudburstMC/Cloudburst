package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

/**
 * Called on the server thread when a player has loaded the area around them, after joining, respawning, a teleport or
 * a change of world. When that takes longer than 100 ticks, the event fires anyway and {@link #isTimeout()} is true.
 */
public class PlayerClientLoadedWorldEvent extends PlayerEvent {

    private final boolean timeout;

    public PlayerClientLoadedWorldEvent(Player player, boolean timeout) {
        super(player);
        this.timeout = timeout;
    }

    /**
     * Returns whether the event fired because the player had not loaded within 100 ticks.
     *
     * @return true if the player may not have loaded yet
     */
    public boolean isTimeout() {
        return this.timeout;
    }
}
