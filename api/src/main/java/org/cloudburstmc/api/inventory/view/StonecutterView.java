package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockStonecutterSlotGroup;

/**
 * Represents the stonecutter container view.
 */
public interface StonecutterView extends ContainerView {

    /**
     * Returns the input and result slots of this stonecutter.
     */
    BlockStonecutterSlotGroup getStonecutter();
}
