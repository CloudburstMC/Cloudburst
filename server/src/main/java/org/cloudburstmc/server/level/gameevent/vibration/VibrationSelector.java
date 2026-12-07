package org.cloudburstmc.server.level.gameevent.vibration;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Optional;

/**
 * Picks one vibration out of those a listener hears during a tick: the nearest, and among equally
 * near ones the highest frequency.
 */
public class VibrationSelector {

    private @Nullable VibrationInfo candidate;
    @Getter
    private long candidateTick = -1;

    /**
     * Offers a vibration heard during a tick. It only replaces a candidate from the same tick.
     *
     * @param vibration the vibration
     * @param tick      the game time it was heard
     */
    public void addCandidate(VibrationInfo vibration, long tick) {
        if (this.shouldReplace(vibration, tick)) {
            this.candidate = vibration;
            this.candidateTick = tick;
        }
    }

    /**
     * Returns the chosen vibration once the tick it was heard in has passed.
     *
     * @param time the current game time
     * @return the vibration, or empty while none is ready
     */
    public Optional<VibrationInfo> chosenCandidate(long time) {
        return this.candidate != null && this.candidateTick < time ? Optional.of(this.candidate) : Optional.empty();
    }

    /**
     * Forgets the candidate.
     */
    public void startOver() {
        this.candidate = null;
        this.candidateTick = -1;
    }

    public @Nullable VibrationInfo getCandidate() {
        return this.candidate;
    }

    /**
     * Restores a saved candidate.
     *
     * @param candidate the vibration, or {@code null} for none
     * @param tick      the game time it was heard
     */
    public void restore(@Nullable VibrationInfo candidate, long tick) {
        this.candidate = candidate;
        this.candidateTick = candidate == null ? -1 : tick;
    }

    private boolean shouldReplace(VibrationInfo vibration, long tick) {
        if (this.candidate == null) {
            return true;
        }

        if (tick != this.candidateTick) {
            return false;
        }

        if (vibration.distance() < this.candidate.distance()) {
            return true;
        }

        if (vibration.distance() > this.candidate.distance()) {
            return false;
        }

        return vibration.gameEvent().getVibrationLevel() > this.candidate.gameEvent().getVibrationLevel();
    }
}
