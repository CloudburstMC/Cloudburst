package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.PlayerSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Base slot group implementation for slot groups owned by a player. Adds a {@link CloudPlayer} holder
 * reference; used as the parent for cursor, hotbar, player inventory, ender chest, and offhand views.
 */
public class CloudPlayerSlotGroup extends CloudSlotGroup implements PlayerSlotGroup {

    protected final CloudPlayer holder;

    protected CloudPlayerSlotGroup(SlotGroupType<?> type, CloudPlayer holder, CloudInventory inventoryStorage) {
        super(type, inventoryStorage);
        this.holder = holder;
    }

    protected CloudPlayerSlotGroup(SlotGroupType<?> type, CloudPlayer holder, CloudInventory inventoryStorage, int size, int offset) {
        super(type, inventoryStorage, size, offset);
        this.holder = holder;
    }

    @Override
    public CloudPlayer getHolder() {
        return holder;
    }
}
