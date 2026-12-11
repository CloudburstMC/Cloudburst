package org.cloudburstmc.api.inventory.slot;

/**
 * A {@link LoomSlotGroup} backed by a real loom block in the world.
 * Adds access to the backing {@link org.cloudburstmc.api.block.Block} via
 * {@link StatelessBlockSlotGroup}.
 *
 * <p>Looms have no associated block entity, so
 * {@link StatelessBlockSlotGroup#getBlockEntity()} always returns {@code null}.</p>
 *
 * @see LoomSlotGroup
 * @see StatelessBlockSlotGroup
 */
public interface BlockLoomSlotGroup extends LoomSlotGroup, StatelessBlockSlotGroup {
}
