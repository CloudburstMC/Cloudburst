package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.crafting.StonecuttingRecipe;
import org.cloudburstmc.api.inventory.view.StonecutterView;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Called when a player requests a different stonecutting recipe.
 */
public class PlayerStonecutterRecipeSelectEvent extends CancellablePlayerEvent {

    private final StonecutterView view;
    private StonecuttingRecipe recipe;

    public PlayerStonecutterRecipeSelectEvent(Player player, StonecutterView view, StonecuttingRecipe recipe) {
        super(player);
        this.view = Objects.requireNonNull(view, "view");
        this.recipe = Objects.requireNonNull(recipe, "recipe");
    }

    /**
     * Returns the view where the recipe was selected.
     */
    public StonecutterView getView() {
        return this.view;
    }

    /**
     * Returns the proposed recipe.
     */
    public StonecuttingRecipe getRecipe() {
        return this.recipe;
    }

    /**
     * Replaces the proposed recipe. The replacement must be registered and accept the current input.
     *
     * @param recipe the replacement recipe
     */
    public void setRecipe(StonecuttingRecipe recipe) {
        this.recipe = Objects.requireNonNull(recipe, "recipe");
    }
}
