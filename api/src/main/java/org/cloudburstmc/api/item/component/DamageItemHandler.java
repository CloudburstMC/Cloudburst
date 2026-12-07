package org.cloudburstmc.api.item.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.ItemStack;

/**
 * Applies durability damage to an item stack.
 */
@FunctionalInterface
public interface DamageItemHandler {

    /**
     * Applies gameplay durability damage, including the item's durability protection.
     * The default behavior leaves creative players' items unchanged.
     *
     * @param itemStack the item to damage
     * @param damage    the requested durability damage, with non-positive amounts leaving the item unchanged
     * @param owner     the entity holding the item, or null when a block uses it
     * @return the resulting item, or {@link ItemStack#EMPTY} if the item broke
     */
    ItemStack execute(ItemStack itemStack, int damage, @Nullable Entity owner);
}
