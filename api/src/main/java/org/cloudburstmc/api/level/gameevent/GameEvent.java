package org.cloudburstmc.api.level.gameevent;

import lombok.EqualsAndHashCode;
import org.cloudburstmc.api.util.Identifier;

import java.util.Set;

import static java.util.Objects.requireNonNull;

/**
 * Something that happened in a level which nearby listeners, such as sculk sensors, can detect.
 */
@EqualsAndHashCode(of = "id")
public class GameEvent {

    /**
     * The range in blocks within which listeners are notified unless a game event sets its own.
     */
    public static final int DEFAULT_RANGE = 16;

    /**
     * The vibration level of game events that vibration listeners ignore.
     */
    public static final int NO_VIBRATION_LEVEL = 0;

    private final Identifier id;
    private final int range;
    private final int vibrationLevel;
    private final Set<GameEventTag> tags;

    /**
     * Creates a game event.
     *
     * @param id             the stable identifier
     * @param range          the range in blocks within which listeners are notified
     * @param vibrationLevel the vibration level from {@code 0} to {@code 15}, where {@code 0} means none
     * @param tags           the tags of the game event
     */
    public GameEvent(Identifier id, int range, int vibrationLevel, Set<GameEventTag> tags) {
        this.id = requireNonNull(id, "id");
        if (range < 0) {
            throw new IllegalArgumentException("range must be non-negative");
        }

        if (vibrationLevel < NO_VIBRATION_LEVEL || vibrationLevel > 15) {
            throw new IllegalArgumentException("vibrationLevel must be between 0 and 15");
        }

        this.range = range;
        this.vibrationLevel = vibrationLevel;
        this.tags = Set.copyOf(requireNonNull(tags, "tags"));
    }

    /**
     * Returns the identifier of this game event.
     *
     * @return the identifier
     */
    public Identifier getId() {
        return this.id;
    }

    /**
     * Returns the range in blocks within which listeners are notified of this game event.
     *
     * @return the range
     */
    public int getRange() {
        return this.range;
    }

    /**
     * Returns the vibration level of this game event. Sculk sensors output it to comparators
     * and calibrated sculk sensors filter by it.
     *
     * @return the level from {@code 1} to {@code 15}, or {@link #NO_VIBRATION_LEVEL}
     */
    public int getVibrationLevel() {
        return this.vibrationLevel;
    }

    /**
     * Returns the tags of this game event.
     *
     * @return the tags
     */
    public Set<GameEventTag> getTags() {
        return this.tags;
    }

    /**
     * Checks whether this game event has a tag.
     *
     * @param tag the tag
     * @return whether this game event has the tag
     */
    public boolean is(GameEventTag tag) {
        return this.tags.contains(requireNonNull(tag, "tag"));
    }

    @Override
    public String toString() {
        return this.id.toString();
    }
}
