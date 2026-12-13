package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;

import static java.util.Objects.requireNonNull;

/**
 * Called before an entity stops riding another entity. Cancellation prevents voluntary dismounting.
 * For a living passenger leaving a vehicle, the vehicle-exit event runs first.
 */
public class EntityDismountEvent extends CancellableEntityEvent {

    private final Entity dismounted;

    /**
     * Creates a cancellable dismount event.
     *
     * @param entity     the entity attempting to dismount
     * @param dismounted the entity being left
     */
    public EntityDismountEvent(Entity entity, Entity dismounted) {
        this(entity, dismounted, true);
    }

    /**
     * @param entity      the entity attempting to dismount
     * @param dismounted  the entity being left
     * @param cancellable whether cancellation may prevent dismounting
     */
    public EntityDismountEvent(Entity entity, Entity dismounted, boolean cancellable) {
        super(cancellable);
        this.entity = requireNonNull(entity, "entity");
        this.dismounted = requireNonNull(dismounted, "dismounted");
    }

    /**
     * @return the entity being left
     */
    public Entity getDismounted() {
        return this.dismounted;
    }

    /**
     * @return whether cancellation can keep the entity mounted
     */
    public boolean isCancellable() {
        return this.cancellation().canCancel();
    }
}
