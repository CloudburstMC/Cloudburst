package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.ComplexBlockHandler;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.PlaceBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.blockentity.SkullBlockEntity;

@UtilityClass
public class SkullBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, _, player, face, _) -> {
        if (player == null) {
            return state;
        }

        if (face == Direction.DOWN) {
            return null;
        }

        return state.withTrait(BlockTraits.FACING_DIRECTION, face);
    };

    public static final PlaceBlockHandler ON_PLACE = (state, block, player, face, _) -> {
        if (!block.getLevel().setBlockState(block.getPosition(), state, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE)) {
            return false;
        }

        if (player != null && face == Direction.UP && block.getLevel().getBlockEntity(block.getPosition()) instanceof SkullBlockEntity skull) {
            skull.setRotation(SkullBlockEntity.rotationFromYaw(player.getYaw()));
        }

        return true;
    };

    public static final ComplexBlockHandler UPDATE_POWER = block -> {
        if (block.getLevel().getBlockEntity(block.getPosition()) instanceof SkullBlockEntity skull && !skull.isClosed()) {
            skull.scheduleUpdate();
        }
    };

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, _, _) -> UPDATE_POWER.execute(block);
}
