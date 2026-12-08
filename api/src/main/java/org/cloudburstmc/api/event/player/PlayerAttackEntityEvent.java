package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.InteractionEntity;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Fired before a player's melee attack. Cancelling prevents damage and other combat effects.
 * Hits on an {@link InteractionEntity} also fire this event but never deal damage.
 */
public class PlayerAttackEntityEvent extends CancellablePlayerEvent {

    private final Entity target;

    /**
     * Creates an event for an attempted attack.
     *
     * @param player the attacking player
     * @param target the entity being attacked
     */
    public PlayerAttackEntityEvent(Player player, Entity target) {
        super(player);
        this.target = Objects.requireNonNull(target, "target");
    }

    /**
     * @return the attack target
     */
    public Entity getTarget() {
        return this.target;
    }
}
