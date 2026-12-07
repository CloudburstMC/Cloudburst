package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.ShapeUpdateHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.server.block.util.PlacementSupport;

@UtilityClass
public class StandingWallBlockHandlers {

    private static final float ROTATION_STEP = 22.5f;
    private static final int ROTATION_MASK = 15;

    public static final SurviveBlockHandler CAN_SURVIVE = block -> hasSupport(block, supportSide(block.getState()));

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) ->
            direction == supportSide(block.getState()) && !CAN_SURVIVE.execute(block) ? BlockStates.AIR : block.getState();

    public static PlacementStateHandler placement(BlockType standing, BlockType wall) {
        return (state, block, player, face, _) -> {
            Direction[] directions = PlacementSupport.nearestLookingDirections(player, face);
            BlockState wallState = wallState(wall, block, directions);
            for (Direction direction : directions) {
                if (direction == Direction.UP) {
                    continue;
                }

                BlockState candidate = direction == Direction.DOWN ? standingState(state, block, player, standing) : wallState;
                if (candidate != null) {
                    return candidate;
                }
            }

            return null;
        };
    }

    public static CardinalDirection rotation(float yaw) {
        return CardinalDirection.values()[Math.round((yaw + 180f) / ROTATION_STEP) & ROTATION_MASK];
    }

    private static @Nullable BlockState standingState(BlockState state, Block block, @Nullable Player player, BlockType standing) {
        if (!hasSupport(block, Direction.DOWN)) {
            return null;
        }

        BlockState standingState = standing.getDefaultState().copyTraits(state);
        return player == null ? standingState : standingState.withTrait(BlockTraits.SIGN_DIRECTION, rotation(player.getYaw()));
    }

    private static @Nullable BlockState wallState(BlockType wall, Block block, Direction[] directions) {
        for (Direction direction : directions) {
            if (direction.getAxis().isHorizontal() && hasSupport(block, direction)) {
                return wall.getDefaultState().withTrait(BlockTraits.FACING_DIRECTION, direction.getOpposite());
            }
        }

        return null;
    }

    private static boolean hasSupport(Block block, Direction support) {
        Block supportingBlock = block.getSide(support);
        return supportingBlock.requireComponent(BlockComponents.IS_SOLID_SUPPORT).execute(supportingBlock.getState());
    }

    private static Direction supportSide(BlockState state) {
        return state.getTraits().containsKey(BlockTraits.FACING_DIRECTION)
                ? state.ensureTrait(BlockTraits.FACING_DIRECTION).getOpposite()
                : Direction.DOWN;
    }
}
