package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.block.util.PlacementSupport;

import java.util.List;

@UtilityClass
public class ShelfMushroomBlockHandlers {

    public static final SurviveBlockHandler CAN_SURVIVE = block -> PlacementSupport.hasFullFaceSupport(block.getLevel(), block.getPosition(), facing(block.getState()));

    public static final FertilizeBlockHandler FERTILIZE = (block, _, _) -> {
        BlockState state = block.getState();
        if (state.ensureTrait(BlockTraits.SHELF_MUSHROOM_GROWTH) != 0) {
            return FertilizationResult.none();
        }

        BlockState grown = state.withTrait(BlockTraits.SHELF_MUSHROOM_GROWTH, 1);
        return new FertilizationResult(List.of(new BlockCapture(block, grown)), List.of());
    };

    public static final BlockLootHandler GET_LOOT = (block, _) ->
            List.of(ItemStack.from(block.getState().getType().getDefaultState())
                    .withCount(block.getState().ensureTrait(BlockTraits.SHELF_MUSHROOM_GROWTH) + 1));

    public static final FallOnBlockHandler ON_BOUNCE = (block, entity, _) -> {
        if (!(entity instanceof DroppedItem) && entity.getType() != EntityTypes.TNT) {
            block.getLevel().playSound(block.getPosition(), SoundTypes.BLOCK_SHELF_MUSHROOM_LAND);
        }
    };

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, _) -> {
        for (Direction direction : PlacementSupport.nearestLookingDirections(player, face)) {
            if (!direction.getAxis().isHorizontal()) {
                continue;
            }

            Direction outward = direction.getOpposite();
            if (PlacementSupport.hasFullFaceSupport(block.getLevel(), block.getPosition(), outward)) {
                return state.withTrait(BlockTraits.CARDINAL_DIRECTION, outward.getCardinalDirection());
            }
        }

        return null;
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, _) ->
            direction == facing(block.getState()).getOpposite() && !CAN_SURVIVE.execute(block) ? BlockStates.AIR : block.getState();

    private static Direction facing(BlockState state) {
        return state.ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection();
    }
}
