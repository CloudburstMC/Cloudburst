package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;

public class BlockBurnEvent extends CancellableBlockEvent {

    public BlockBurnEvent(Block block) {
        super(block);
    }


}
