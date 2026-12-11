package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.inventory.InventoryView;

/**
 * Called when an inventory view closes or the client rejects its opening.
 *
 * <p>This event cannot be cancelled. For a virtual inventory, the player has already
 * been removed from its viewers before listeners run.</p>
 */
public class InventoryCloseEvent extends InventoryEvent {

    private final InventoryCloseReason reason;

    public InventoryCloseEvent(InventoryView view) {
        this(view, InventoryCloseReason.UNKNOWN);
    }

    public InventoryCloseEvent(InventoryView view, InventoryCloseReason reason) {
        super(view);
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
