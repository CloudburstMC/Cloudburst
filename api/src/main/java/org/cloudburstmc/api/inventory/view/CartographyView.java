package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.CartographySlotGroup;

/**
 * Represents the cartography table container view.
 */
public interface CartographyView extends ContainerView {

    /**
     * @return the two input slots and the result slot
     */
    CartographySlotGroup getCartography();
}
