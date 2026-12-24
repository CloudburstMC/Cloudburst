package org.cloudburstmc.server.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.event.block.BlockGrowEvent;
import org.cloudburstmc.api.event.level.StructureGrowEvent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;

import java.util.List;

/**
 * Dispatches growth events and applies accepted changes.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BlockGrowth {

    /**
     * Grows a block unless a listener cancels it or changes the block first.
     *
     * @param flags the {@link org.cloudburstmc.api.level.BlockUpdateFlags} to apply
     * @return whether the block grew
     */
    public static boolean grow(Block block, BlockState grown, int flags) {
        BlockGrowEvent event = growEvent(block, grown);
        if (event.cancellation().isCancelled() || block.getLevel().getBlockState(block.getPosition()) != block.getState()) {
            return false;
        }

        block.set(event.getNewState(), flags);
        return true;
    }

    /**
     * Proposes growing a block with fertilizer. Canceling the growth still uses up the fertilizer.
     */
    public static FertilizationResult fertilize(Block block, BlockState grown) {
        BlockGrowEvent event = growEvent(block, grown);
        return event.cancellation().isCancelled() ? FertilizationResult.unchanged() : new FertilizationResult(List.of(new BlockCapture(block, event.getNewState())), List.of());
    }

    public static boolean growTree(Block source, TreeGrowthResult tree) {
        StructureGrowEvent event = treeEvent(source, null, false, tree);
        return !event.cancellation().isCancelled() && BlockCaptures.apply(source, event.getBlocks());
    }

    public static StructureGrowEvent treeEvent(Block block, @Nullable Player player, boolean bonemeal, TreeGrowthResult tree) {
        StructureGrowEvent event = new StructureGrowEvent(Location.from(block.getPosition(), block.getLevel()), tree.type(), bonemeal, player, tree.changes());
        block.getLevel().getServer().getEventManager().fire(event);
        return event;
    }

    private static BlockGrowEvent growEvent(Block block, BlockState grown) {
        BlockGrowEvent event = new BlockGrowEvent(block, grown);
        block.getLevel().getServer().getEventManager().fire(event);
        return event;
    }
}
