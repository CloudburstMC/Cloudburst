package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.level.Level;

public class LevelUnloadEvent extends CancellableLevelEvent {

    public LevelUnloadEvent(Level level) {
        super(level);
    }

}
