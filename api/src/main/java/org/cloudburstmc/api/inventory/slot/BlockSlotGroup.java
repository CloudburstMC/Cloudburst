package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.blockentity.BlockEntity;

/**
 * A {@link SlotGroup} backed by a block in the world.
 *
 * <p>Groups for blocks without a persistent block entity implement {@link StatelessBlockSlotGroup}.</p>
 *
 * @param <E> the block entity type backing this slot group
 */
public interface BlockSlotGroup<E extends BlockEntity> extends SlotGroup {

    /**
     * Returns the block backing this slot group.
     *
     * @return the block
     */
    Block getBlock();

    /**
     * Returns the block entity backing this slot group.
     *
     * <p>May return {@code null} for blocks that have no persistent block entity
     * (e.g. crafting table, smithing table) or if the block entity has been removed.</p>
     *
     * <p>When the block entity is itself the slot group, returns that same object.</p>
     *
     * @return the block entity, or {@code null}
     */
    E getBlockEntity();
}
