package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockHopperSlotGroup;

/**
 * Represents an open hopper view.
 */
public interface HopperView extends ContainerView {

    /**
     * Returns the section containing the hopper's 5 item slots.
     *
     * @return the hopper slot group
     */
    BlockHopperSlotGroup getHopper();
}
