package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.AnvilSlotGroup;

/**
 * Represents an open anvil view.
 */
public interface AnvilView extends ContainerView {

    /**
     * Returns the section giving access to the input, material, result, and repair cost.
     *
     * @return the anvil section
     */
    AnvilSlotGroup getAnvil();
}
