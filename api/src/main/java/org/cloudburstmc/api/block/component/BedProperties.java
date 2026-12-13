package org.cloudburstmc.api.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.level.sound.SoundType;

/**
 * Properties that control respawn changes, consumption and explosions when a bed is used.
 *
 * @param setsRespawn             whether sleeping changes the player's respawn point
 * @param consumedOnLeave         whether the bed is removed when its sleeper gets up
 * @param explodesWhenUnavailable whether using the bed in a dimension where sleeping is unavailable causes an explosion
 * @param consumptionSound        the sound played when the bed is consumed, or {@code null} for no sound
 */
public record BedProperties(
        boolean setsRespawn,
        boolean consumedOnLeave,
        boolean explodesWhenUnavailable,
        @Nullable SoundType consumptionSound
) {
}
