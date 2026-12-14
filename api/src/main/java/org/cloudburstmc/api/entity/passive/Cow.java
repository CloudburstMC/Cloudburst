package org.cloudburstmc.api.entity.passive;

import org.cloudburstmc.api.entity.Breedable;

/**
 * The standard dairy cow, distinct from {@link Mooshroom}.
 */
public interface Cow extends AbstractCow, Breedable {

    /**
     * Returns this cow's variant.
     */
    CowVariant getVariant();

    /**
     * Changes this cow's variant.
     *
     * @param variant the new variant
     */
    void setVariant(CowVariant variant);
}
