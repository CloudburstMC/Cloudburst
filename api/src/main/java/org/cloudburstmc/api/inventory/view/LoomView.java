package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockLoomSlotGroup;

/**
 * Represents the loom container view.
 */
public interface LoomView extends ContainerView {

    /**
     * Returns the input and result slots for the loom.
     */
    BlockLoomSlotGroup getLoom();
}
