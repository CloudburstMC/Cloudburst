package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;

import java.util.List;
import java.util.Objects;

/**
 * Called before an entity is replaced by one or more entities.
 * The replacements have not spawned. Cancelling keeps the original entity
 * and prevents the replacements from spawning.
 */
public class EntityTransformEvent extends CancellableEntityEvent {

    private final List<Entity> transformedEntities;
    private final EntityTransformReason transformReason;

    /**
     * Creates an event for a pending transformation.
     *
     * @param entity              the original entity
     * @param transformedEntities the prepared replacements, in transformation order
     * @param transformReason     reason for the transformation
     * @throws IllegalArgumentException if the replacement list is empty
     */
    public EntityTransformEvent(Entity entity, List<? extends Entity> transformedEntities, EntityTransformReason transformReason) {
        this.entity = Objects.requireNonNull(entity, "entity");
        this.transformedEntities = List.copyOf(transformedEntities);
        this.transformReason = Objects.requireNonNull(transformReason, "transformReason");

        if (this.transformedEntities.isEmpty()) {
            throw new IllegalArgumentException("A transformation must have at least one replacement");
        }
    }

    /**
     * Returns an immutable list of the entities proposed to replace the original.
     */
    public List<Entity> getTransformedEntities() {
        return this.transformedEntities;
    }

    /**
     * Returns the first entry in {@link #getTransformedEntities()}.
     */
    public Entity getTransformedEntity() {
        return this.transformedEntities.getFirst();
    }

    /**
     * Returns why the original entity is being replaced.
     */
    public EntityTransformReason getTransformReason() {
        return this.transformReason;
    }
}
