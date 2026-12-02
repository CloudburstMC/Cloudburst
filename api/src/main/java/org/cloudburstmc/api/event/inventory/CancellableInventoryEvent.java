package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.inventory.InventoryScreen;

/**
 * An inventory event that listeners can cancel.
 */
public abstract class CancellableInventoryEvent extends InventoryEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableInventoryEvent(InventoryScreen screen) {
        super(screen);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
