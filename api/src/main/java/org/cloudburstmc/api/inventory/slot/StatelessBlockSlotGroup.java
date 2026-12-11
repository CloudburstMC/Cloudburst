package org.cloudburstmc.api.inventory.slot;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.blockentity.BlockEntity;

/**
 * Slots for a block without a persistent block entity, such as a crafting table or loom.
 * {@link #getBlockEntity()} always returns {@code null}.
 *
 * @see BlockSlotGroup
 */
public interface StatelessBlockSlotGroup extends BlockSlotGroup<BlockEntity> {

    /**
     * Always returns {@code null}. This block has no persistent block entity.
     *
     * @return {@code null}
     */
    @Override
    @Nullable
    default BlockEntity getBlockEntity() {
        return null;
    }
}
