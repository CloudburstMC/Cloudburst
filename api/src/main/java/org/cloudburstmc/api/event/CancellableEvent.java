package org.cloudburstmc.api.event;

/**
 * An event that listeners can cancel.
 */
public abstract class CancellableEvent extends Event implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableEvent() {
        super();
    }

    protected CancellableEvent(boolean asynchronous) {
        super(asynchronous);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
