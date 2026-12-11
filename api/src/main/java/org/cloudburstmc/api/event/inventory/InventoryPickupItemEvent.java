package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.event.CancellableEvent;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;

/**
 * Called when a player's inventory picks up a dropped item from the ground.
 *
 * <p>This event operates on a {@link PlayerInventorySlotGroup} (the player's main inventory)
 * rather than an open view, because picking up items does not require the inventory
 * view to be open.</p>
 */
public class InventoryPickupItemEvent extends CancellableEvent {

    private final PlayerInventorySlotGroup inventory;
    private final DroppedItem item;

    public InventoryPickupItemEvent(PlayerInventorySlotGroup inventory, DroppedItem item) {
        this.inventory = inventory;
        this.item = item;
    }

    /**
     * Returns the player inventory that will receive the dropped item.
     *
     * @return the target player inventory
     */
    public PlayerInventorySlotGroup getInventory() {
        return inventory;
    }

    /**
     * Returns the dropped item entity that the inventory is about to pick up.
     *
     * @return the dropped item entity
     */
    public DroppedItem getItem() {
        return item;
    }
}
