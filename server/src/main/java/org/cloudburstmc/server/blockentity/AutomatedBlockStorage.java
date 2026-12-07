package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.inventory.ItemContainer;
import org.cloudburstmc.api.inventory.view.SlotGroup;
import org.cloudburstmc.server.container.TransferContainer;
import org.jspecify.annotations.Nullable;

/**
 * A block entity that hoppers, droppers and crafters move items into and out of.
 */
public interface AutomatedBlockStorage extends BlockEntity, ItemContainer, TransferContainer {

    @Override
    default ItemContainer transferSlots() {
        return this;
    }

    @Override
    default @Nullable SlotGroup transferView() {
        return this instanceof SlotGroup group ? group : null;
    }
}
