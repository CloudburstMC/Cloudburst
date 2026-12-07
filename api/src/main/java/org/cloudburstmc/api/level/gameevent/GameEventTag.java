package org.cloudburstmc.api.level.gameevent;

import lombok.EqualsAndHashCode;
import org.cloudburstmc.api.util.Identifier;

import static java.util.Objects.requireNonNull;

/**
 * Identifies a group of game events that listeners treat alike.
 */
@EqualsAndHashCode(of = "id")
public class GameEventTag {

    private final Identifier id;

    private GameEventTag(Identifier id) {
        this.id = requireNonNull(id, "id");
    }

    /**
     * Creates a game event tag key.
     *
     * @param id the tag identifier
     * @return the tag key
     */
    public static GameEventTag of(Identifier id) {
        return new GameEventTag(id);
    }

    /**
     * Returns the tag identifier.
     *
     * @return the tag identifier
     */
    public Identifier getId() {
        return this.id;
    }

    @Override
    public String toString() {
        return "#" + this.id;
    }
}
