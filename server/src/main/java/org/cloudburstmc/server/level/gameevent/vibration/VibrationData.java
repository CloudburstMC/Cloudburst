package org.cloudburstmc.server.level.gameevent.vibration;

import lombok.Getter;
import lombok.Setter;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * The vibration state of one listener: the vibration on its way and the candidates for the next.
 */
@Getter
@Setter
public class VibrationData {

    private final VibrationSelector selectionStrategy = new VibrationSelector();
    private @Nullable VibrationInfo currentVibration;
    private int travelTimeInTicks;
    private boolean reloadVibrationParticle;

    public void decrementTravelTime() {
        this.travelTimeInTicks = Math.max(0, this.travelTimeInTicks - 1);
    }
}
