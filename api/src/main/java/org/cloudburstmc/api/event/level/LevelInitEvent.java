package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.level.Level;

@Deprecated()
public class LevelInitEvent extends LevelEvent {

    public LevelInitEvent(Level level) {
        super(level);
    }

}
