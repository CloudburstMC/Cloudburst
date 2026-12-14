package org.cloudburstmc.api.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.EntitySnapshot;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.List;

/**
 * Editable hive contents in a block capture, without live bee entry or release.
 */
public interface BeehiveState extends BlockEntityState {

    /**
     * @return the captured occupant count
     */
    int getEntityCount();

    /**
     * @return the captured capacity
     */
    int getMaxEntities();

    /**
     * Changes capacity without removing occupants.
     *
     * @param maximum positive capacity
     * @throws IllegalArgumentException if maximum is less than one
     */
    void setMaxEntities(int maximum);

    /**
     * @return the remembered flower position, or null
     */
    @Nullable
    Vector3i getFlower();

    /**
     * @param position flower position, or null to forget it
     */
    void setFlower(@Nullable Vector3i position);

    /**
     * @return immutable snapshots of the stored bees whose types are available
     */
    List<EntitySnapshot> getEntities();

    /**
     * Adds a captured bee without spawning or removing a live entity or firing events.
     * A full hive remains unchanged.
     *
     * @param bee the captured bee
     * @throws IllegalArgumentException if the snapshot is not a bee
     */
    void addEntity(EntitySnapshot bee);

    /**
     * Removes all captured occupants without spawning entities.
     */
    void clearEntities();
}
