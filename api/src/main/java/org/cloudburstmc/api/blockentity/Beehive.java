package org.cloudburstmc.api.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.passive.Bee;
import org.cloudburstmc.math.vector.Vector3i;

/**
 * The occupants and shared flower position of a bee nest or beehive.
 */
public interface Beehive extends EntityBlockStorage<Bee> {

    /**
     * @return the remembered flower position in this level, or {@code null}
     */
    @Nullable
    Vector3i getFlower();

    /**
     * @param position the flower position in this level, or {@code null} to forget it
     */
    void setFlower(@Nullable Vector3i position);

    /**
     * @return whether campfire smoke is calming the occupants
     */
    boolean isSedated();
}
