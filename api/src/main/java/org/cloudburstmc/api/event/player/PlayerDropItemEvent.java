package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;

/**
 * Fired before a player drops an item from their inventory.
 * Cancelling prevents the drop and leaves the item in the inventory.
 */
public class PlayerDropItemEvent extends CancellablePlayerEvent {

    private final ItemStack drop;

    public PlayerDropItemEvent(Player player, ItemStack drop) {
        super(player);
        this.drop = drop;
    }

    public ItemStack getItem() {
        return this.drop;
    }
}
