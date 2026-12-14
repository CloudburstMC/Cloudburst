package org.cloudburstmc.api.entity.passive;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Ageable;
import org.cloudburstmc.math.vector.Vector3i;

/**
 * The flying pollinator associated with nests and hives.
 */
public interface Bee extends Ageable {

    /**
     * @return whether this bee carries nectar
     */
    boolean hasNectar();

    /**
     * @param nectar whether the bee carries nectar
     */
    void setNectar(boolean nectar);

    /**
     * @return whether the bee has used its stinger
     */
    boolean hasStung();

    /**
     * @param stung whether the bee has used its stinger
     */
    void setStung(boolean stung);

    /**
     * @return its remembered flower position in this level, or {@code null}
     */
    @Nullable
    Vector3i getFlower();

    /**
     * @param position its remembered flower position in this level, or {@code null} to forget it
     */
    void setFlower(@Nullable Vector3i position);

    /**
     * @return its remembered hive position in this level, or {@code null}
     */
    @Nullable
    Vector3i getHive();

    /**
     * @param position its remembered hive position in this level, or {@code null} to forget it
     */
    void setHive(@Nullable Vector3i position);
}
