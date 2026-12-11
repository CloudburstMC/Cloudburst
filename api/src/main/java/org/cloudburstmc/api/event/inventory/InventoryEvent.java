package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.inventory.InventoryView;
import org.cloudburstmc.api.player.Player;

/**
 * Base event for actions on an open inventory view.
 *
 * <p>Transfers and pickups that do not involve an open window have their own events.</p>
 */
public abstract class InventoryEvent extends Event {

    protected final InventoryView view;

    public InventoryEvent(InventoryView view) {
        this.view = view;
    }

    /**
     * Returns the inventory view (open window) that this event is about.
     *
     * @return the inventory view
     */
    public InventoryView getView() {
        return view;
    }

    /**
     * Returns the player who has this inventory view open.
     *
     * @return the player
     */
    public Player getPlayer() {
        return view.getPlayer();
    }
}
