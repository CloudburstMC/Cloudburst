package org.cloudburstmc.api.inventory.slot;

/**
 * A {@link CartographySlotGroup} backed by a real cartography table block in the world.
 * Adds access to the backing {@link org.cloudburstmc.api.block.Block} via
 * {@link BlockSlotGroup}.
 *
 * <p>Cartography tables have no associated block entity, so
 * {@link StatelessBlockSlotGroup#getBlockEntity()} always returns {@code null}.</p>
 *
 * @see CartographySlotGroup
 * @see StatelessBlockSlotGroup
 */
public interface BlockCartographySlotGroup extends CartographySlotGroup, StatelessBlockSlotGroup {
}
