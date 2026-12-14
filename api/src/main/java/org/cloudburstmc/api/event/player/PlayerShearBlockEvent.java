package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Called before a player uses shears on a block, not when mining with shears.
 * Cancellation prevents the shearing changes, drops and tool damage.
 */
public class PlayerShearBlockEvent extends CancellablePlayerEvent {

    private final Block block;
    private final ItemStack item;
    private final EquipmentSlot hand;
    private final List<ItemStack> drops;

    /**
     * @param player the player shearing the block
     * @param block  the block before shearing
     * @param item   the tool used
     * @param hand   the hand holding the tool
     * @param drops  the proposed drops
     */
    public PlayerShearBlockEvent(Player player, Block block, ItemStack item, EquipmentSlot hand, List<ItemStack> drops) {
        super(player);
        this.block = Objects.requireNonNull(block, "block");
        this.item = Objects.requireNonNull(item, "item");
        this.hand = Objects.requireNonNull(hand, "hand");
        this.drops = new ArrayList<>(drops);
    }

    /**
     * @return the block before shearing
     */
    public Block getBlock() {
        return this.block;
    }

    /**
     * @return the tool used
     */
    public ItemStack getItem() {
        return this.item;
    }

    /**
     * @return the hand holding the tool
     */
    public EquipmentSlot getHand() {
        return this.hand;
    }

    /**
     * @return the mutable list of items to drop if shearing succeeds
     */
    public List<ItemStack> getDrops() {
        return this.drops;
    }
}
