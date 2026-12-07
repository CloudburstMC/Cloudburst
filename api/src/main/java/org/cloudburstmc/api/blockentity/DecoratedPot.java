package org.cloudburstmc.api.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.data.PotDecorations;

import java.util.Map;

/**
 * A decorated pot, the single stack it holds and the item shown on each side.
 */
public interface DecoratedPot extends BlockEntity {

    /**
     * Returns the stack in the pot.
     *
     * @return the stack, or an empty stack
     */
    ItemStack getStoredItem();

    /**
     * Replaces the stack in the pot.
     *
     * @param item the stack, or an empty stack
     */
    void setStoredItem(ItemStack item);

    /**
     * Returns the item shown on each side.
     *
     * @return the sides, {@link PotDecorations#EMPTY} for a pot without decorations
     */
    PotDecorations getDecorations();

    /**
     * Replaces the item shown on each side.
     *
     * @param decorations the sides
     */
    void setDecorations(PotDecorations decorations);

    /**
     * Returns the item shown on one side. An empty side reads as a brick.
     *
     * @param side the side to read
     * @return the item on that side
     */
    ItemType getSherd(DecoratedPotSide side);

    /**
     * Sets the item shown on one side. A brick or null leaves the side empty.
     *
     * @param side  the side to set
     * @param sherd a brick, a pottery sherd, or null
     * @throws IllegalArgumentException if the item is neither a brick nor a pottery sherd
     */
    void setSherd(DecoratedPotSide side, @Nullable ItemType sherd);

    /**
     * Returns the item shown on every side. Empty sides read as a brick.
     *
     * @return the item on each side
     */
    Map<DecoratedPotSide, ItemType> getSherds();

    /**
     * Makes the pot wobble.
     *
     * @param style the way the pot wobbles
     */
    void startWobble(DecoratedPotWobbleStyle style);
}
