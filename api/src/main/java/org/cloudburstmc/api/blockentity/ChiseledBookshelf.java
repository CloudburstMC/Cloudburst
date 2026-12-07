package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * A chiseled bookshelf and the six books it holds.
 */
public interface ChiseledBookshelf extends BlockEntity {

    /**
     * Returns the book in a slot.
     *
     * @param slot the slot, from 0 to 5
     * @return the book, or an empty stack
     */
    ItemStack getBook(int slot);

    /**
     * Puts a book in a slot or empties it. Anything other than a book leaves the slot as it is.
     *
     * @param slot the slot, from 0 to 5
     * @param book the book, or an empty stack
     */
    void setBook(int slot, ItemStack book);

    /**
     * Returns the slot a book was last put in or taken from.
     *
     * @return the slot, or -1 when no book was moved yet
     */
    int getLastInteractedSlot();

    /**
     * Sets the slot a book was last put in or taken from, which comparators read.
     *
     * @param slot the slot, or -1 for none
     * @throws IllegalArgumentException if the slot is outside the shelf
     */
    void setLastInteractedSlot(int slot);

    /**
     * Returns the slot under a position on the front of the shelf.
     *
     * @param position the position relative to the block, each axis from 0 to 1
     * @return the slot, or -1 when the shelf does not face a horizontal direction
     */
    int getSlot(Vector3f position);
}
