package org.cloudburstmc.server.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.TreeGrowthResult;
import org.cloudburstmc.api.event.level.StructureGrowEvent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;

/**
 * Dispatches tree growth events and applies accepted captures.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BlockGrowth {

    public static boolean growTree(Block source, TreeGrowthResult tree) {
        StructureGrowEvent event = treeEvent(source, null, false, tree);
        return !event.cancellation().isCancelled() && BlockCaptures.apply(source, event.getBlocks());
    }

    public static StructureGrowEvent treeEvent(Block block, @Nullable Player player, boolean bonemeal, TreeGrowthResult tree) {
        StructureGrowEvent event = new StructureGrowEvent(Location.from(block.getPosition(), block.getLevel()), tree.type(), bonemeal, player, tree.changes());
        block.getLevel().getServer().getEventManager().fire(event);
        return event;
    }
}
