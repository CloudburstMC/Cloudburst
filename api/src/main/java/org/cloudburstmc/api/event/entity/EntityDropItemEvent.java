package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.misc.DroppedItem;

import static java.util.Objects.requireNonNull;

/**
 * Called before an item produced by an entity enters the world. Cancelling
 * suppresses the drop without undoing the action that produced it.
 */
public class EntityDropItemEvent extends CancellableEntityEvent {

    private final DroppedItem itemDrop;

    /**
     * @param entity   the entity that produced the item
     * @param itemDrop the prepared drop
     */
    public EntityDropItemEvent(Entity entity, DroppedItem itemDrop) {
        this.entity = requireNonNull(entity, "entity");
        this.itemDrop = requireNonNull(itemDrop, "itemDrop");
    }

    /**
     * Returns the prepared item entity.
     */
    public DroppedItem getItemDrop() {
        return this.itemDrop;
    }
}
