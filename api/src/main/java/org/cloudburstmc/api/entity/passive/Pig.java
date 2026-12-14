package org.cloudburstmc.api.entity.passive;

import org.cloudburstmc.api.entity.Breedable;

/**
 * The Overworld livestock pig, distinct from a piglin.
 */
public interface Pig extends Breedable {

    /**
     * Returns this pig's variant.
     */
    PigVariant getVariant();

    /**
     * Changes this pig's variant.
     *
     * @param variant the new variant
     */
    void setVariant(PigVariant variant);
}
