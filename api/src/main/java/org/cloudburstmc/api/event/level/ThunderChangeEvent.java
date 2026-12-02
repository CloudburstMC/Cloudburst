package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.level.Level;

public class ThunderChangeEvent extends CancellableWeatherEvent {

    private final boolean to;

    public ThunderChangeEvent(Level level, boolean to) {
        super(level);
        this.to = to;
    }

    /**
     * Gets the state of thunder that the world is being set to
     *
     * @return true if the thunder is being set to start, false otherwise
     */
    public boolean toThunderState() {
        return to;
    }

}
