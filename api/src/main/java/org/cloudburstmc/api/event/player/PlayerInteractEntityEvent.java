package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * Fired before a player interacts with an entity. Cancelling prevents the interaction.
 * Attacks fire {@link PlayerAttackEntityEvent} instead.
 */
public class PlayerInteractEntityEvent extends CancellablePlayerEvent {

    protected final Entity entity;
    protected final ItemStack item;
    protected final Vector3f clickedPos;

    /**
     * Creates an event for an entity interaction.
     *
     * @param player     the interacting player
     * @param entity     the target entity
     * @param item       the held item, or {@link ItemStack#EMPTY} for an empty hand
     * @param clickedPos the hit position reported by the client
     */
    public PlayerInteractEntityEvent(Player player, Entity entity, ItemStack item, Vector3f clickedPos) {
        super(player);
        this.entity = entity;
        this.item = item;
        this.clickedPos = clickedPos;
    }

    /**
     * @return the interaction target
     */
    public Entity getEntity() {
        return this.entity;
    }

    /**
     * @return the held item, or {@link ItemStack#EMPTY} for an empty hand
     */
    public ItemStack getItem() {
        return this.item;
    }

    /**
     * @return the world-space hit position reported by the client
     */
    public Vector3f getClickedPos() {
        return clickedPos;
    }
}
