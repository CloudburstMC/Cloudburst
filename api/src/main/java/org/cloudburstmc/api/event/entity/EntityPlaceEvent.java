package org.cloudburstmc.api.event.entity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;

import static java.util.Objects.requireNonNull;

/**
 * Called before an item places an entity. Cancellation prevents placement and item consumption.
 */
public class EntityPlaceEvent extends CancellableEntityEvent {

    private final @Nullable Player player;
    private final Block block;
    private final Direction blockFace;
    private final EquipmentSlot hand;

    /**
     * @param entity    the entity being placed
     * @param player    the player placing it, or {@code null} for non-player placement
     * @param block     the targeted block
     * @param blockFace the targeted face
     * @param hand      the hand used to place the entity
     * @throws IllegalArgumentException if the slot is neither {@link EquipmentSlot#MAIN_HAND} nor {@link EquipmentSlot#OFF_HAND}
     */
    public EntityPlaceEvent(Entity entity, @Nullable Player player, Block block, Direction blockFace, EquipmentSlot hand) {
        this.entity = requireNonNull(entity, "entity");
        this.player = player;
        this.block = requireNonNull(block, "block");
        this.blockFace = requireNonNull(blockFace, "blockFace");
        this.hand = requireNonNull(hand, "hand");
        if (hand != EquipmentSlot.MAIN_HAND && hand != EquipmentSlot.OFF_HAND) {
            throw new IllegalArgumentException("Placement requires a hand slot");
        }
    }

    /**
     * @return the placing player, or {@code null} for non-player placement
     */
    public @Nullable Player getPlayer() {
        return this.player;
    }

    /**
     * @return the targeted block
     */
    public Block getBlock() {
        return this.block;
    }

    /**
     * @return the targeted face
     */
    public Direction getBlockFace() {
        return this.blockFace;
    }

    /**
     * @return the hand used to place the entity
     */
    public EquipmentSlot getHand() {
        return this.hand;
    }
}
