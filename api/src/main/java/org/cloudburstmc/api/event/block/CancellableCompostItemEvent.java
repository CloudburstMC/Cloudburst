package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.item.ItemStack;

/**
 * A compost item event that listeners can cancel.
 */
public abstract class CancellableCompostItemEvent extends CompostItemEvent implements Cancellable {

    private final Cancellation cancellation = new Cancellation();

    protected CancellableCompostItemEvent(Block composter, ItemStack item, int levelsToRaise) {
        super(composter, item, levelsToRaise);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
