package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;

/**
 * An entity event that listeners can cancel.
 */
public abstract class CancellableEntityEvent extends EntityEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableEntityEvent() {
        super();
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
