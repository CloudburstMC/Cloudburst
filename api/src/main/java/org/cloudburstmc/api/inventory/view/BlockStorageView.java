package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.blockentity.BlockEntity;

/**
 * Storage slots backed by a block entity, such as a chest, barrel or shulker box.
 * Use {@link #getBlock()} and {@link #getBlockEntity()} to access the backing container.
 */
public interface BlockStorageView extends StorageView, BlockSlotGroup<BlockEntity> {
}
