package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.entity.projectile.Arrow;
import org.cloudburstmc.api.event.CancellableEvent;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;

/**
 * Called when a player's inventory picks up an arrow from the ground.
 *
 * <p>This event operates on a {@link PlayerInventorySlotGroup} (the player's main inventory)
 * rather than an open view, because picking up items does not require the inventory
 * view to be open.</p>
 */
public class InventoryPickupArrowEvent extends CancellableEvent {

    private final PlayerInventorySlotGroup inventory;
    private final Arrow arrow;

    public InventoryPickupArrowEvent(PlayerInventorySlotGroup inventory, Arrow arrow) {
        this.inventory = inventory;
        this.arrow = arrow;
    }

    /**
     * Returns the player inventory that will receive the arrow.
     *
     * @return the target player inventory
     */
    public PlayerInventorySlotGroup getInventory() {
        return inventory;
    }

    /**
     * Returns the arrow entity that the inventory is about to pick up.
     *
     * @return the arrow entity
     */
    public Arrow getArrow() {
        return arrow;
    }
}
