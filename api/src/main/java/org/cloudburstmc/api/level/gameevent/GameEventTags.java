package org.cloudburstmc.api.level.gameevent;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.util.Identifier;

/**
 * Built-in game event tags.
 */
@UtilityClass
public class GameEventTags {

    /**
     * Game events that vibration listeners such as sculk sensors can detect.
     */
    public static final GameEventTag VIBRATIONS = tag("vibrations");

    /**
     * Game events that are not detected when their source entity is sneaking.
     */
    public static final GameEventTag IGNORE_VIBRATIONS_SNEAKING = tag("ignore_vibrations_sneaking");

    private static GameEventTag tag(String id) {
        return GameEventTag.of(Identifier.parse(id));
    }
}
