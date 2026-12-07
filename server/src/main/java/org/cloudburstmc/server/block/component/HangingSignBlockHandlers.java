package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.SupportType;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.ShapeUpdateHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.block.util.PlacementSupport;

@UtilityClass
public class HangingSignBlockHandlers {

    private static final int CARDINAL_STEP = 4;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, _) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        Direction[] directions = PlacementSupport.nearestLookingDirections(player, face);
        BlockState wall = wallState(state, level, position, face, directions);
        for (Direction direction : directions) {
            if (direction == Direction.DOWN) {
                continue;
            }

            BlockState candidate = direction == Direction.UP ? ceilingState(state, level, position, player) : wall;
            if (candidate != null) {
                return candidate;
            }
        }

        return null;
    };

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        BlockState state = block.getState();
        return state.ensureTrait(BlockTraits.IS_HANGING)
                ? canHangUnder(block.getLevel(), block.getPosition())
                : canHangOnWall(block.getLevel(), block.getPosition(), state.ensureTrait(BlockTraits.FACING_DIRECTION));
    };

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = block.getState();
        boolean support = state.ensureTrait(BlockTraits.IS_HANGING)
                ? direction == Direction.UP
                : direction.getAxis() == state.ensureTrait(BlockTraits.FACING_DIRECTION).rotateClockwise().getAxis();
        return support && !CAN_SURVIVE.execute(block) ? BlockStates.AIR : state;
    };

    private static @Nullable BlockState ceilingState(BlockState state, Level level, Vector3i position, @Nullable Player player) {
        if (!canHangUnder(level, position)) {
            return null;
        }

        BlockState above = level.getBlockState(Direction.UP.relative(position));
        boolean sneaking = player != null && player.isSneaking();
        Direction facing = player == null ? Direction.NORTH : player.getHorizontalDirection();
        boolean attached = sneaking || !BlockSupport.isCollisionFaceFull(above, Direction.DOWN);
        if (!sneaking && isHangingSign(above)) {
            Direction aboveFacing = hangingDirection(above);
            if (aboveFacing != null && aboveFacing.getAxis() == facing.getAxis()) {
                attached = false;
            }
        }

        BlockState ceiling = state.withTrait(BlockTraits.IS_HANGING, true).withTrait(BlockTraits.IS_ATTACHED, attached);
        if (!attached) {
            return ceiling.withTrait(BlockTraits.FACING_DIRECTION, facing.getOpposite());
        }

        return player == null ? ceiling : ceiling.withTrait(BlockTraits.SIGN_DIRECTION, StandingWallBlockHandlers.rotation(player.getYaw()));
    }

    private static @Nullable BlockState wallState(BlockState state, Level level, Vector3i position, Direction face, Direction[] directions) {
        for (Direction direction : directions) {
            if (direction.getAxis().isHorizontal() && direction.getAxis() != face.getAxis() && canHangOnWall(level, position, direction.getOpposite())) {
                return state.withTrait(BlockTraits.IS_HANGING, false)
                        .withTrait(BlockTraits.IS_ATTACHED, false)
                        .withTrait(BlockTraits.FACING_DIRECTION, direction.getOpposite());
            }
        }

        return null;
    }

    private static boolean canHangUnder(Level level, Vector3i position) {
        return PlacementSupport.hasCenterFaceSupport(level, position, Direction.DOWN);
    }

    private static boolean canHangOnWall(Level level, Vector3i position, Direction facing) {
        Direction clockwise = facing.rotateClockwise();
        Direction counterClockwise = facing.rotateCounterClockwise();
        return canAttachTo(level, clockwise.relative(position), counterClockwise, facing)
                || canAttachTo(level, counterClockwise.relative(position), clockwise, facing);
    }

    private static boolean canAttachTo(Level level, Vector3i attachPosition, Direction side, Direction facing) {
        BlockState other = level.getBlockState(attachPosition);
        if (isHangingSign(other) && !other.ensureTrait(BlockTraits.IS_HANGING)) {
            return other.ensureTrait(BlockTraits.FACING_DIRECTION).getAxis() == facing.getAxis();
        }

        return BlockSupport.isFaceSturdy(level, attachPosition, side, SupportType.FULL);
    }

    private static boolean isHangingSign(BlockState state) {
        return state.getTraits().containsKey(BlockTraits.IS_HANGING) && state.getTraits().containsKey(BlockTraits.SIGN_DIRECTION);
    }

    private static @Nullable Direction hangingDirection(BlockState state) {
        if (!state.ensureTrait(BlockTraits.IS_HANGING) || !state.ensureTrait(BlockTraits.IS_ATTACHED)) {
            return state.ensureTrait(BlockTraits.FACING_DIRECTION);
        }

        CardinalDirection rotation = state.ensureTrait(BlockTraits.SIGN_DIRECTION);
        return rotation.ordinal() % CARDINAL_STEP == 0 ? rotation.toDirection() : null;
    }
}
