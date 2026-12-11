package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.SmithingSlotGroup;

/**
 * An open smithing table.
 */
public interface SmithingView extends ContainerView {

    /**
     * @return the smithing inputs and result preview
     */
    SmithingSlotGroup getSmithing();
}
