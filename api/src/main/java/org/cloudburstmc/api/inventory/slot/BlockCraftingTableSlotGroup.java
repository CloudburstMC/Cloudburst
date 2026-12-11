package org.cloudburstmc.api.inventory.slot;

/**
 * A {@link CraftingTableSlotGroup} backed by a real crafting table block in the world.
 * Adds access to the backing {@link org.cloudburstmc.api.block.Block} via
 * {@link BlockSlotGroup}.
 *
 * <p>Crafting tables have no associated block entity, so
 * {@link StatelessBlockSlotGroup#getBlockEntity()} always returns {@code null}.</p>
 *
 * @see CraftingTableSlotGroup
 * @see StatelessBlockSlotGroup
 */
public interface BlockCraftingTableSlotGroup extends CraftingTableSlotGroup, StatelessBlockSlotGroup {
}
