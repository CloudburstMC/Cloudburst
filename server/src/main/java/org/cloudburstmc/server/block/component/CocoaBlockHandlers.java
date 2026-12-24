package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.ShapeUpdateHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.block.util.PlacementSupport;

@UtilityClass
public class CocoaBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, _) -> {
        for (Direction direction : PlacementSupport.nearestLookingDirections(player, face)) {
            if (direction.getAxis().isHorizontal() && block.getSide(direction).getState().is(BlockTags.SUPPORTS_COCOA)) {
                return state.withTrait(BlockTraits.DIRECTION, direction.getOpposite());
            }
        }

        return null;
    };

    public static final SurviveBlockHandler CAN_SURVIVE = block -> block.getSide(supportDirection(block.getState())).getState().is(BlockTags.SUPPORTS_COCOA);

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, _) -> direction == supportDirection(block.getState()) && !CAN_SURVIVE.execute(block) ? BlockStates.AIR : block.getState();

    private static Direction supportDirection(BlockState state) {
        return state.ensureTrait(BlockTraits.DIRECTION).getOpposite();
    }
}
