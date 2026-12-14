package org.cloudburstmc.api.entity.passive;

import org.cloudburstmc.api.entity.Breedable;

/**
 * The egg-laying livestock bird.
 */
public interface Chicken extends Breedable {

    /**
     * Returns this chicken's variant.
     */
    ChickenVariant getVariant();

    /**
     * Changes this chicken's variant.
     *
     * @param variant the new variant
     */
    void setVariant(ChickenVariant variant);
}
