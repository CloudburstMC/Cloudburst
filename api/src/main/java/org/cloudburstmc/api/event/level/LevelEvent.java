package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.level.Level;

public abstract class LevelEvent extends Event {

    private final Level level;

    public LevelEvent(Level level) {
        this.level = level;
    }

    public Level getLevel() {
        return level;
    }
}
