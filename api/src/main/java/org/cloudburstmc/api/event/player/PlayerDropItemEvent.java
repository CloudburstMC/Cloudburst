package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.player.Player;

import static java.util.Objects.requireNonNull;

/**
 * Called before an item dropped by a player enters the world.
 * Cancelling leaves the item in the inventory.
 */
public class PlayerDropItemEvent extends CancellablePlayerEvent {

    private final DroppedItem itemDrop;

    /**
     * @param player   the player dropping the item
     * @param itemDrop the prepared drop
     */
    public PlayerDropItemEvent(Player player, DroppedItem itemDrop) {
        super(player);
        this.itemDrop = requireNonNull(itemDrop, "itemDrop");
    }

    /**
     * Returns the prepared drop. Closing it discards the item without returning it to the inventory.
     */
    public DroppedItem getItemDrop() {
        return this.itemDrop;
    }
}
