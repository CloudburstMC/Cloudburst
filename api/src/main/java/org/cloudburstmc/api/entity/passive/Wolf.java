package org.cloudburstmc.api.entity.passive;

/**
 * The tameable canine mob.
 */
public interface Wolf extends Tameable {

    /**
     * Returns this wolf's sound variant.
     */
    WolfSoundVariant getSoundVariant();

    /**
     * Changes this wolf's voice without changing its appearance.
     *
     * @param variant the new sound variant
     */
    void setSoundVariant(WolfSoundVariant variant);
}
