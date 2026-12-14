package org.cloudburstmc.api.entity.component;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.hostile.Zombie;
import org.cloudburstmc.api.level.sound.SoundType;

import java.util.Objects;

/**
 * Configures a zombie conversion caused by sustained exposure.
 * Leaving the exposure condition cancels the conversion and resets its progress.
 *
 * @param resultType      entity type produced by the conversion
 * @param exposureTicks   non-negative exposure time in ticks before the conversion countdown starts
 * @param conversionTicks non-negative length of the conversion countdown in ticks
 * @param sound           sound played when the conversion completes
 */
public record ZombieConversionProperties(EntityType<? extends Zombie> resultType, int exposureTicks, int conversionTicks, SoundType sound) {

    /**
     * Creates conversion properties.
     *
     * @throws IllegalArgumentException if either duration is negative
     */
    public ZombieConversionProperties {
        Objects.requireNonNull(resultType, "resultType");
        Objects.requireNonNull(sound, "sound");

        if (exposureTicks < 0 || conversionTicks < 0) {
            throw new IllegalArgumentException("Conversion durations must be non-negative");
        }
    }
}
