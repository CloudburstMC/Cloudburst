package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;

/**
 * An entity event that listeners can cancel.
 */
public abstract class CancellableEntityEvent extends EntityEvent implements Cancellable {

    private final Cancellation cancellation;

    /**
     * Creates an event whose action can be cancelled.
     */
    protected CancellableEntityEvent() {
        this(true);
    }

    /**
     * @param canCancel whether listeners may cancel the action
     */
    protected CancellableEntityEvent(boolean canCancel) {
        this.cancellation = new Cancellation(canCancel);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
