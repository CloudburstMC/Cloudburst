package org.cloudburstmc.server.block;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.api.util.Direction;

@UtilityClass
public class BlockPlacementTargets {

    public static @Nullable BlockPlacementTarget resolve(BlockState placement, Block adjacent, BlockPlacementContext context) {
        BlockPlacementTarget target = BlockRegistry.get().requireComponent(placement.getType(), BlockComponents.RESOLVE_PLACEMENT_TARGET)
                .execute(placement, adjacent, context);
        if (target == null || target.block().getLevel() != context.clickedBlock().getLevel()) {
            return null;
        }

        int y = target.block().getPosition().getY();
        return y >= target.block().getLevel().getMinHeight() && y < target.block().getLevel().getMaxHeight() ? target : null;
    }

    public static @Nullable BlockPlacementTarget defaultTarget(BlockState placement, Block adjacent, BlockPlacementContext context) {
        Block clicked = context.clickedBlock();
        if (canReplace(clicked, placement, context)) {
            return new BlockPlacementTarget(clicked, Direction.UP);
        }

        return canReplace(adjacent, placement, context) ? new BlockPlacementTarget(adjacent, context.clickedFace()) : null;
    }

    private static boolean canReplace(Block block, BlockState placement, BlockPlacementContext context) {
        return block.requireComponent(BlockComponents.CAN_BE_REPLACED).execute(block, placement, context);
    }
}
