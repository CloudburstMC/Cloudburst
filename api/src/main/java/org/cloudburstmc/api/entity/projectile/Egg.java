package org.cloudburstmc.api.entity.projectile;

import org.cloudburstmc.api.item.ItemStack;

/**
 * A thrown egg that may hatch on impact.
 */
public interface Egg extends Projectile {

    /**
     * Returns the single egg carried by this projectile.
     *
     * @return the egg item
     */
    ItemStack getItemStack();

    /**
     * Sets the egg used for rendering, impact particles and hatching.
     *
     * @param item a white, brown or blue egg, normalized to a count of one
     * @throws IllegalArgumentException if the item is empty or is not an egg
     */
    void setItemStack(ItemStack item);
}
