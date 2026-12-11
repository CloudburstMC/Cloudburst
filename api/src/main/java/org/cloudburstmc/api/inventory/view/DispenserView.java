package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockDispenserSlotGroup;

/**
 * Represents an open dispenser view.
 */
public interface DispenserView extends ContainerView {

    /**
     * Returns the 3×3 item grid section of this container.
     *
     * @return the dispenser slot group
     */
    BlockDispenserSlotGroup getDispenser();
}
