package org.cloudburstmc.server.container;

import org.cloudburstmc.api.inventory.ItemContainer;
import org.cloudburstmc.api.inventory.view.SlotGroup;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.jspecify.annotations.Nullable;

import java.util.stream.IntStream;

/**
 * Slots that hoppers, droppers and crafters move items into and out of, with the rules for each
 * face.
 */
public interface TransferContainer {

    /**
     * Returns the slots items move through. A double chest gives both halves.
     *
     * @return the slots
     */
    ItemContainer transferSlots();

    /**
     * Returns the slots reachable through a face, in the order transfers try them.
     *
     * @param face the face of this container the items pass
     * @return the slot indexes
     */
    default int[] slotsForFace(Direction face) {
        return allSlots(this.transferSlots());
    }

    /**
     * Returns whether an item may go into a slot.
     *
     * @param slot the slot
     * @param item the item
     * @param face the face the item enters through, or null for an item picked up from the world
     * @return whether the item may go in
     */
    default boolean canPlaceItem(int slot, ItemStack item, @Nullable Direction face) {
        return true;
    }

    /**
     * Returns whether an item may leave a slot.
     *
     * @param into the slots the item goes to
     * @param slot the slot
     * @param item the item in the slot
     * @param face the face the item leaves through
     * @return whether the item may leave
     */
    default boolean canTakeItem(ItemContainer into, int slot, ItemStack item, Direction face) {
        return true;
    }

    /**
     * Returns the view move events name for these slots.
     *
     * @return the view, or null when the slots have none
     */
    @Nullable SlotGroup transferView();

    /**
     * Runs after an item moved into or out of the slots.
     */
    default void transferChanged() {
    }

    /**
     * Runs when an item moves into the slots while all of them were empty.
     *
     * @param from the container the item came from, or null when it came from the world
     */
    default void filledFromEmpty(@Nullable TransferContainer from) {
    }

    /**
     * Returns every slot of a container in order.
     *
     * @param slots the container
     * @return the slot indexes
     */
    static int[] allSlots(ItemContainer slots) {
        return IntStream.range(0, slots.size()).toArray();
    }
}
