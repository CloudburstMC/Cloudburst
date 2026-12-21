package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;

import java.util.List;

/**
 * Called when one placement changes multiple block positions.
 * Cancellation restores all replaced blocks.
 */
public class BlockMultiPlaceEvent extends BlockPlaceEvent {

    private final List<Block> replacedStates;

    /**
     * @param replacedStates the blocks before placement, with the primary position first
     * @param blockAgainst   the block clicked for placement
     * @param itemInHand     the item used for placement
     * @param player         the player placing the blocks
     * @param canBuild       whether server policy permits placement
     * @param hand           the hand used for placement
     */
    public BlockMultiPlaceEvent(List<Block> replacedStates, Block blockAgainst, ItemStack itemInHand, Player player, boolean canBuild, EquipmentSlot hand) {
        super(replacedStates.getFirst().refresh(), replacedStates.getFirst(), blockAgainst, itemInHand, player, canBuild, hand);
        this.replacedStates = List.copyOf(replacedStates);
    }

    /**
     * Returns the blocks captured before placement, including both layers.
     *
     * @return an immutable list with the primary placement position first
     */
    public List<Block> getReplacedBlockStates() {
        return this.replacedStates;
    }
}
