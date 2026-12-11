package org.cloudburstmc.api.event.inventory;

import org.cloudburstmc.api.inventory.slot.CartographySlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.view.CartographyView;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Fired before a player takes a cartography result. Cancelling leaves both inputs unchanged.
 */
public class CartographyItemEvent extends InventoryClickEvent {

    /**
     * @param view             the cartography view
     * @param source           the prepared result
     * @param destination      the item already in the destination slot
     * @param click            the click gesture
     * @param destinationSlot  the destination's inventory slot
     * @param destinationGroup the destination slot group
     * @param result           the proposed destination item
     */
    public CartographyItemEvent(CartographyView view, ItemStack source, ItemStack destination, ClickType click, int destinationSlot, SlotGroup destinationGroup, ItemStack result) {
        super(view, 2, view.getCartography(), source, destination, ActionType.TAKE, click, destinationSlot, destinationGroup, result);
    }

    /**
     * @return the cartography table's input and result slots
     */
    public CartographySlotGroup getInventory() {
        return ((CartographyView) this.getView()).getCartography();
    }
}
