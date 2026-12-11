package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.blockentity.BlockEntity;

/**
 * Storage slots backed by a block entity, such as a chest, barrel or shulker box.
 * Use {@link #getBlock()} and {@link #getBlockEntity()} to access the backing container.
 */
public interface BlockStorageSlotGroup extends StorageSlotGroup, BlockSlotGroup<BlockEntity> {
}
