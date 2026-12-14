package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.projectile.Egg;
import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.player.Player;

import static java.util.Objects.requireNonNull;

/**
 * Called before a thrown egg can produce offspring, even when it would not
 * normally hatch. For player throws, the player event can change the initial result.
 */
public class ThrownEggHatchEvent extends Event {

    private final Egg egg;
    private boolean hatching;
    private byte numHatches;
    private EntityType<?> hatchingType;

    /**
     * @param egg          the thrown egg
     * @param hatching     whether the egg may hatch
     * @param numHatches   the non-negative hatch count
     * @param hatchingType the registered non-player entity type
     */
    public ThrownEggHatchEvent(Egg egg, boolean hatching, byte numHatches, EntityType<?> hatchingType) {
        this.egg = requireNonNull(egg, "egg");
        this.hatching = hatching;
        this.setNumHatches(numHatches);
        this.setHatchingType(hatchingType);
    }

    /**
     * Returns the egg that hit a block or entity.
     */
    public Egg getEgg() {
        return this.egg;
    }

    /**
     * Returns whether the egg may hatch. A positive hatch count is also required.
     */
    public boolean isHatching() {
        return this.hatching;
    }

    /**
     * Enables or suppresses hatching without changing the hatch count.
     *
     * @param hatching whether the egg may hatch
     */
    public void setHatching(boolean hatching) {
        this.hatching = hatching;
    }

    /**
     * Returns the number of entities to hatch if hatching is enabled.
     */
    public byte getNumHatches() {
        return this.numHatches;
    }

    /**
     * Sets the number of entities to hatch. The count is ignored when hatching is disabled.
     *
     * @param numHatches the non-negative number of entities
     * @throws IllegalArgumentException if the count is negative
     */
    public void setNumHatches(byte numHatches) {
        if (numHatches < 0) {
            throw new IllegalArgumentException("Hatch count must not be negative");
        }

        this.numHatches = numHatches;
    }

    /**
     * Returns the type of entity to hatch.
     */
    public EntityType<?> getHatchingType() {
        return this.hatchingType;
    }

    /**
     * Sets the type of entity to hatch.
     *
     * @param hatchingType the registered non-player entity type
     * @throws IllegalArgumentException if the type represents a player
     */
    public void setHatchingType(EntityType<?> hatchingType) {
        requireNonNull(hatchingType, "hatchingType");
        if (hatchingType == EntityTypes.PLAYER || Player.class.isAssignableFrom(hatchingType.getEntityClass())) {
            throw new IllegalArgumentException("A player cannot hatch from an egg");
        }

        this.hatchingType = hatchingType;
    }
}
