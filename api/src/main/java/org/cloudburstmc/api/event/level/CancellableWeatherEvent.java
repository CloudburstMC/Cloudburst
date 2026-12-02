package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.level.Level;

/**
 * A weather event that listeners can cancel.
 */
public abstract class CancellableWeatherEvent extends WeatherEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableWeatherEvent(Level level) {
        super(level);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
