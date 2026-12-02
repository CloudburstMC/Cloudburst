package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.level.Level;

/**
 * A level event that listeners can cancel.
 */
public abstract class CancellableLevelEvent extends LevelEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableLevelEvent(Level level) {
        super(level);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
