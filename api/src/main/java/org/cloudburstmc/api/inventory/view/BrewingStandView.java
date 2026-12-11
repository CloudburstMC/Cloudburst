package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockBrewingStandSlotGroup;

/**
 * Represents an open brewing stand view.
 */
public interface BrewingStandView extends ContainerView {

    /**
     * Returns the section giving access to the ingredient and fuel slots.
     *
     * @return the brewing stand section
     */
    BlockBrewingStandSlotGroup getBrewingStand();
}
