package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.server.inventory.TransferInventory;
import org.jspecify.annotations.Nullable;

/**
 * A block entity that hoppers, droppers and crafters move items into and out of.
 */
public interface AutomatedBlockStorage extends BlockEntity, Inventory, TransferInventory {

    @Override
    default Inventory transferSlots() {
        return this;
    }

    @Override
    default @Nullable SlotGroup transferSlotGroup() {
        return this instanceof SlotGroup group ? group : null;
    }
}
