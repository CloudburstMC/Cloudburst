package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.blockentity.Chest;

/**
 * A view for a single or double chest.
 */
public interface ChestView extends StorageView {

    /**
     * Returns the chest half used to open this view.
     */
    Chest getChest();
}
