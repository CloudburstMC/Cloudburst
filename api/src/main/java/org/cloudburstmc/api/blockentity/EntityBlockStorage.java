package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.entity.Entity;

import java.util.List;

/**
 * A block entity that stores entities until they are released back into the level.
 *
 * @param <T> the kind of entity it stores
 */
public interface EntityBlockStorage<T extends Entity> extends BlockEntity {

    /**
     * @return whether no more entities can enter
     */
    boolean isFull();

    /**
     * @return the number of stored entities
     */
    int getEntityCount();

    /**
     * @return the storage capacity
     */
    int getMaxEntities();

    /**
     * Sets the capacity without removing existing occupants.
     *
     * @param maximum the new capacity, at least one
     * @throws IllegalArgumentException if the capacity is less than one
     */
    void setMaxEntities(int maximum);

    /**
     * Stores an entity after {@link org.cloudburstmc.api.event.entity.EntityEnterBlockEvent}
     * is accepted. The entity need not have been spawned. Successful storage removes
     * the original entity. A full storage or canceled entry leaves it unstored.
     *
     * @param entity the entity entering the block, in this block's level
     * @throws IllegalArgumentException if the entity belongs to another level or has an unsupported type
     */
    void addEntity(T entity);

    /**
     * Releases occupants without waiting for their normal departure conditions.
     * Occupants with a blocked exit or canceled spawn remain stored.
     *
     * @return the entities successfully released
     */
    List<T> releaseEntities();

    /**
     * Removes every occupant without spawning it.
     */
    void clearEntities();
}
