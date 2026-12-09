package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;

import java.util.Objects;

/**
 * Called before an entity is replaced during a conversion.
 * The event's entity is the original, and the replacement has not spawned.
 * Cancelling prevents the conversion.
 */
public class EntityTransformEvent extends CancellableEntityEvent {

    private final Entity transformedEntity;

    /**
     * Creates an event for a pending conversion.
     *
     * @param entity            the original entity
     * @param transformedEntity the prepared replacement, which has not spawned
     */
    public EntityTransformEvent(Entity entity, Entity transformedEntity) {
        this.entity = Objects.requireNonNull(entity, "entity");
        this.transformedEntity = Objects.requireNonNull(transformedEntity, "transformedEntity");
    }

    /**
     * Returns the entity proposed to replace the original.
     *
     * @return the prepared replacement entity
     */
    public Entity getTransformedEntity() {
        return this.transformedEntity;
    }
}
