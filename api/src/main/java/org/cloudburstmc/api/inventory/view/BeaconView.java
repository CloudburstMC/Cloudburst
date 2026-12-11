package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockBeaconSlotGroup;

/**
 * An open beacon inventory.
 */
public interface BeaconView extends ContainerView {

    /**
     * Returns the beacon's payment slot.
     */
    BlockBeaconSlotGroup getBeacon();
}
