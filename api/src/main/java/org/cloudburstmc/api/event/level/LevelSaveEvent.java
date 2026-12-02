package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.level.Level;

public class LevelSaveEvent extends LevelEvent {

    public LevelSaveEvent(Level level) {
        super(level);
    }

}
