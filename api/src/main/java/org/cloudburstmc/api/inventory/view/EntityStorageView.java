package org.cloudburstmc.api.inventory.view;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;

/**
 * A storage view backed by an entity's persistent inventory.
 */
public interface EntityStorageView extends ContainerView {

    /**
     * @return the entity that owns the inventory
     */
    Entity getEntity();

    /**
     * @return the entity's storage slots
     */
    StorageSlotGroup getStorage();
}
