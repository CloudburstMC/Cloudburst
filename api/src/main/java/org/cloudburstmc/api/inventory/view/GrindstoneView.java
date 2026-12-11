package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.GrindstoneSlotGroup;

/**
 * An open grindstone.
 */
public interface GrindstoneView extends ContainerView {

    /**
     * @return the grindstone inputs and result preview
     */
    GrindstoneSlotGroup getGrindstone();
}
