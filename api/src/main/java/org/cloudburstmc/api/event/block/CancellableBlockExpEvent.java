package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;

/**
 * A block experience event that listeners can cancel.
 */
public abstract class CancellableBlockExpEvent extends BlockExpEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableBlockExpEvent(Block block, int expToDrop) {
        super(block, expToDrop);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
