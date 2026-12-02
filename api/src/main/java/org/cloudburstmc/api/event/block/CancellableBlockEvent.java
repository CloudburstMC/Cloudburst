package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;

/**
 * A block event that listeners can cancel.
 */
public abstract class CancellableBlockEvent extends BlockEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableBlockEvent(Block block) {
        super(block);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
