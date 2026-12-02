package org.cloudburstmc.api.event;

/**
 * Whether listeners let an event's action happen or cancel it.
 */
public class Cancellation {

    private final boolean canCancel;
    private boolean cancelled;

    public Cancellation() {
        this(true);
    }

    /**
     * Creates an allowed state. When {@code canCancel} is false, {@link #cancel()} has no effect.
     */
    public Cancellation(boolean canCancel) {
        this.canCancel = canCancel;
    }

    public boolean canCancel() {
        return this.canCancel;
    }

    public boolean isCancelled() {
        return this.cancelled;
    }

    public void cancel() {
        if (this.canCancel) {
            this.cancelled = true;
        }
    }

    public void allow() {
        this.cancelled = false;
    }
}
