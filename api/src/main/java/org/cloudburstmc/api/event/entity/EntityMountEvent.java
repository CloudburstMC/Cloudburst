package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;

import static java.util.Objects.requireNonNull;

/**
 * Called before an entity starts riding another entity. Cancellation prevents mounting.
 * For a living passenger entering a vehicle, the vehicle-enter event runs first.
 */
public class EntityMountEvent extends CancellableEntityEvent {

    private final Entity mount;

    /**
     * @param entity the entity attempting to ride
     * @param mount  the entity that would be ridden
     */
    public EntityMountEvent(Entity entity, Entity mount) {
        this.entity = requireNonNull(entity, "entity");
        this.mount = requireNonNull(mount, "mount");
    }

    /**
     * @return the entity that would be ridden
     */
    public Entity getMount() {
        return this.mount;
    }
}
