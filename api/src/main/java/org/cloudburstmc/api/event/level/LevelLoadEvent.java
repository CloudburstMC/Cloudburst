package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.level.Level;

public class LevelLoadEvent extends LevelEvent {

    public LevelLoadEvent(Level level) {
        super(level);
    }

}
