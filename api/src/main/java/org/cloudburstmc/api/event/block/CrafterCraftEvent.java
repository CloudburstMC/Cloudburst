package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.crafting.CraftingRecipe;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Called when a crafter is about to craft an item.
 */
public class CrafterCraftEvent extends CancellableBlockEvent {

    private final CraftingRecipe recipe;
    private ItemStack result;

    public CrafterCraftEvent(Block crafter, CraftingRecipe recipe, ItemStack result) {
        super(crafter);
        this.recipe = recipe;
        this.result = result;
    }

    /**
     * Gets the item the crafter will put out.
     *
     * @return the result
     */
    public ItemStack getResult() {
        return this.result;
    }

    /**
     * Changes the item the crafter will put out. An empty stack makes the craft fail.
     *
     * @param result the new result
     */
    public void setResult(ItemStack result) {
        this.result = result;
    }

    /**
     * Gets the recipe the crafter matched.
     *
     * @return the recipe
     */
    public CraftingRecipe getRecipe() {
        return this.recipe;
    }
}
