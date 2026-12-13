package org.cloudburstmc.api.entity.component;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.player.Player;

/**
 * Supplies the interaction prompt shown when a player looks at an entity.
 */
@FunctionalInterface
public interface InteractionPromptEntityHandler {

    /**
     * Returns a client translation key, or an empty string when no interaction is available.
     *
     * @param entity the entity being looked at
     * @param player the viewing player
     * @return interaction prompt translation key, or an empty string
     */
    String execute(Entity entity, Player player);
}
