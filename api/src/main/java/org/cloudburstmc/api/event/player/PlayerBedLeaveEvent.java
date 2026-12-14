package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Called before a player leaves a bed. Cancellation keeps the player sleeping.
 */
public class PlayerBedLeaveEvent extends CancellablePlayerEvent {

    private final Block bed;

    /**
     * @param player the sleeping player
     * @param bed    the bed's head block
     */
    public PlayerBedLeaveEvent(Player player, Block bed) {
        super(player);
        this.bed = Objects.requireNonNull(bed, "bed");
    }

    /**
     * Returns the block at the bed's head position.
     */
    public Block getBed() {
        return this.bed;
    }
}
