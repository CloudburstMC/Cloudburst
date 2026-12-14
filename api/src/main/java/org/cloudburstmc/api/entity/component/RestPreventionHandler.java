package org.cloudburstmc.api.entity.component;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.player.Player;

/**
 * Determines whether a nearby entity prevents a player from resting.
 */
@FunctionalInterface
public interface RestPreventionHandler {

    /**
     * Tests whether the entity prevents this player from resting.
     *
     * @param entity the nearby entity
     * @param player the player entering a bed
     * @return whether this entity prevents resting
     */
    boolean execute(Entity entity, Player player);
}
