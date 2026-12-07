package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.block.component.PickBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.server.blockentity.BannerBlockEntity;

import java.util.List;

@UtilityClass
public class BannerBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = StandingWallBlockHandlers.placement(BlockTypes.STANDING_BANNER, BlockTypes.WALL_BANNER);

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        if (block.getLevel().getBlockEntity(block.getPosition()) instanceof BannerBlockEntity banner) {
            return List.of(banner.asItem(true));
        }

        return DefaultBlockHandlers.GET_LOOT.execute(block, context);
    };

    public static final PickBlockHandler GET_PICK_BLOCK = block -> {
        if (block.getLevel().getBlockEntity(block.getPosition()) instanceof BannerBlockEntity banner) {
            return banner.asItem(false);
        }

        return DefaultBlockHandlers.GET_PICK_BLOCK.execute(block);
    };
}
