package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.inventory.InventoryScreen;

/**
 * Called when an inventory screen closes or the client rejects its opening.
 *
 * <p>This event cannot be cancelled. For a virtual inventory, the player has already
 * been removed from its viewers before listeners run.</p>
 */
public class InventoryCloseEvent extends InventoryEvent {

    private final InventoryCloseReason reason;

    public InventoryCloseEvent(InventoryScreen screen) {
        this(screen, InventoryCloseReason.UNKNOWN);
    }

    public InventoryCloseEvent(InventoryScreen screen, InventoryCloseReason reason) {
        super(screen);
        this.reason = reason;
    }

    /**
     * Returns the reason this inventory was closed.
     *
     * @return the close reason
     */
    public InventoryCloseReason getReason() {
        return reason;
    }
}
