package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.inventory.Inventory;

/**
 * A typed section of an inventory, such as a player's armor slots or a furnace's slots.
 */
public interface SlotGroup extends Inventory {

    /**
     * Identifies the kind of slots in this group.
     *
     * @return the slot group type
     */
    SlotGroupType<? extends SlotGroup> getSlotGroupType();
}
