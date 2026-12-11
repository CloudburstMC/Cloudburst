package org.cloudburstmc.api.inventory.slot;

/**
 * The crafting result preview in slot {@code 0}.
 *
 * <p>This is a player-bound slot group. Use {@link SlotGroup#getItem(int)} with slot {@code 0}
 * to read the crafted item, or {@link SlotGroup#setItem(int, org.cloudburstmc.api.item.ItemStack)}
 * to override it.</p>
 */
public interface CreatedOutputSlotGroup extends PlayerSlotGroup {
}
