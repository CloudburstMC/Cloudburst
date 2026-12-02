package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;

public class LeavesDecayEvent extends CancellableBlockEvent {

    public LeavesDecayEvent(Block blockState) {
        super(blockState);
    }

}
