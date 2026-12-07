package org.cloudburstmc.api.crafting;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemStack;

/**
 * A recipe that shapes four bricks or sherds in a diamond into a decorated pot that shows them.
 */
public interface DecoratedPotRecipe extends CraftingRecipe, ComplexRecipe {

    /**
     * Returns whether an item may form one side of the pot.
     *
     * @param item the item to test
     * @return whether the item is a brick or a sherd
     */
    boolean isSide(ItemStack item);

    /**
     * Builds the pot that a full crafting grid holds.
     *
     * @param grid the three rows of three slots, with empty stacks where nothing lies
     * @return the pot, or null when the grid does not hold four sides in a diamond
     */
    @Nullable
    ItemStack assemble(ItemStack[][] grid);
}
