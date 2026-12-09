package org.cloudburstmc.server.container.view;

import org.cloudburstmc.api.inventory.view.SlotGroupType;
import org.cloudburstmc.api.inventory.view.StorageView;
import org.cloudburstmc.server.container.CloudContainer;

/**
 * Storage slots of an in-memory virtual container.
 */
public class CloudVirtualStorageSection extends CloudSlotGroupBase implements StorageView {

    public CloudVirtualStorageSection(SlotGroupType<? extends StorageView> slotGroupType, CloudContainer container) {
        super(slotGroupType, container);
    }
}
