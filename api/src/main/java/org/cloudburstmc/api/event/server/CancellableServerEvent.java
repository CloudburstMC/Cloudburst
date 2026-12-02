package org.cloudburstmc.api.event.server;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;

/**
 * A server event that listeners can cancel.
 */
public abstract class CancellableServerEvent extends ServerEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableServerEvent() {
        super();
    }

    protected CancellableServerEvent(boolean asynchronous) {
        super(asynchronous);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
