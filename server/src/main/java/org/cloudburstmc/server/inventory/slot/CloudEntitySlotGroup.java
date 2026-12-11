package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.EntitySlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * Base slot group implementation for slot groups owned by an entity. Adds a {@link CloudEntity} holder
 * reference; used as the parent for armor and offhand views.
 */
public class CloudEntitySlotGroup extends CloudSlotGroup implements EntitySlotGroup {

    protected final CloudEntity holder;

    protected CloudEntitySlotGroup(SlotGroupType<?> type, CloudEntity holder, CloudInventory inventoryStorage) {
        super(type, inventoryStorage);
        this.holder = holder;
    }

    protected CloudEntitySlotGroup(SlotGroupType<?> type, CloudEntity holder, CloudInventory inventoryStorage, int size, int offset) {
        super(type, inventoryStorage, size, offset);
        this.holder = holder;
    }

    @Override
    public CloudEntity getHolder() {
        return holder;
    }
}
