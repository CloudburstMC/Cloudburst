package org.cloudburstmc.api.entity.passive;

import org.cloudburstmc.api.entity.Mob;

/**
 * The egg-laying livestock bird.
 */
public interface Chicken extends Mob {

    /**
     * Returns the chicken's climate variant.
     *
     * @return the variant
     */
    ChickenVariant getVariant();

    /**
     * Changes the chicken's climate variant.
     *
     * @param variant the variant
     */
    void setVariant(ChickenVariant variant);
}
