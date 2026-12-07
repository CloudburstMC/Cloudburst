package org.cloudburstmc.server.block.util;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.player.Player;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

/**
 * How a pressure plate turns the entities on it into a signal.
 *
 * @param sensitivity  which entities press the plate
 * @param maxWeight    the number of entities that give a full signal, or zero for a plate that
 *                     gives a full signal for any entity
 * @param pressedTicks how long the plate waits before checking again while pressed
 */
public record PressurePlate(PressurePlateSensitivity sensitivity, int maxWeight, int pressedTicks) {

    private static final int BINARY_PRESSED_TICKS = 20;
    private static final int WEIGHTED_PRESSED_TICKS = 10;

    public PressurePlate {
        checkNotNull(sensitivity, "sensitivity");
        checkArgument(maxWeight >= 0, "maxWeight must not be negative");
        checkArgument(pressedTicks > 0, "pressedTicks must be positive");
    }

    /**
     * Creates a plate that gives a full signal while any entity it senses is on it.
     *
     * @param sensitivity which entities press the plate
     * @return the plate
     */
    public static PressurePlate binary(PressurePlateSensitivity sensitivity) {
        return new PressurePlate(sensitivity, 0, BINARY_PRESSED_TICKS);
    }

    /**
     * Creates a plate whose signal grows with the number of entities on it.
     *
     * @param maxWeight the number of entities that give a full signal
     * @return the plate
     */
    public static PressurePlate weighted(int maxWeight) {
        checkArgument(maxWeight > 0, "maxWeight must be positive");
        return new PressurePlate(PressurePlateSensitivity.EVERYTHING, maxWeight, WEIGHTED_PRESSED_TICKS);
    }

    /**
     * Returns the signal for a number of sensed entities.
     *
     * @param count the number of entities on the plate that it senses
     * @return the signal strength
     */
    public int signalStrength(int count) {
        if (count <= 0) {
            return 0;
        }

        if (this.maxWeight == 0) {
            return SignalGetter.MAX_SIGNAL;
        }

        float percent = (float) Math.min(this.maxWeight, count) / this.maxWeight;
        return (int) Math.ceil(percent * SignalGetter.MAX_SIGNAL);
    }

    /**
     * Checks whether an entity presses the plate.
     *
     * @param entity the entity on the plate
     * @return whether the plate senses it
     */
    public boolean senses(Entity entity) {
        if (entity instanceof Player player && player.isSpectator()) {
            return false;
        }

        return switch (this.sensitivity) {
            case EVERYTHING -> true;
            case MOBS -> entity instanceof LivingEntity;
        };
    }
}
