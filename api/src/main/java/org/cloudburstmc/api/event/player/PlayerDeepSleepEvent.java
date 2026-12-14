package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

/**
 * Called once when a player has slept long enough to count toward skipping the night.
 * Cancellation excludes the player until they leave and re-enter a bed.
 */
public class PlayerDeepSleepEvent extends CancellablePlayerEvent {

    /**
     * @param player the sleeping player
     */
    public PlayerDeepSleepEvent(Player player) {
        super(player);
    }
}
