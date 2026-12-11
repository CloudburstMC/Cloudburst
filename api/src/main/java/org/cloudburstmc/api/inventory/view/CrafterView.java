package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.BlockCrafterSlotGroup;
import org.cloudburstmc.api.inventory.slot.CreatedOutputSlotGroup;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Represents an open crafter block view.
 * The crafter holds a 3x3 crafting grid that fires automatically via redstone.
 */
public interface CrafterView extends ContainerView {

    /**
     * Returns the crafter block's 3x3 crafting grid section.
     *
     * @return the crafter slot group
     */
    BlockCrafterSlotGroup getCrafter();

    /**
     * Returns the output slot group for the crafted result.
     *
     * <p>The output slot is transient and holds the item the crafter would produce
     * from the current grid contents. It is only meaningful while this view is
     * open. The crafter block entity has no persistent output slot.</p>
     *
     * @return the created-output slot group, never {@code null}
     */
    CreatedOutputSlotGroup getOutputSlot();

    /**
     * Returns the item currently shown in the crafting result slot, or
     * {@link ItemStack#EMPTY} if the current grid contents do not match any recipe.
     *
     * <p>Equivalent to {@code getOutputSlot().getItem(0)}.</p>
     *
     * @return the crafting result item, never {@code null}
     */
    default ItemStack getResult() {
        return getOutputSlot().getItem(0);
    }
}
