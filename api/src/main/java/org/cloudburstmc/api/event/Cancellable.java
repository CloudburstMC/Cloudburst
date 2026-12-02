package org.cloudburstmc.api.event;

public interface Cancellable {
    /**
     * Returns the cancellation state shared by every listener of this event.
     */
    Cancellation cancellation();
}
