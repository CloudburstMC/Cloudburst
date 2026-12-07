package org.cloudburstmc.server.block.component;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.PlaceBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockSupport;

public class DoorPlaceHandler implements PlaceBlockHandler {

    @Override
    public boolean execute(BlockState blockState, Block block, @Nullable Player player, Direction face, Vector3f clickPosition) {
        if (player == null) {
            return false;
        }

        if (face != Direction.UP) {
            return false;
        }

        Level level = block.getLevel();
        Vector3i blockPosition = block.getPosition();
        if (!blockState.withTrait(BlockTraits.IS_UPPER_BLOCK, false).isSupported(level, blockPosition)) {
            return false;
        }

        Vector3i upperPosition = blockPosition.add(0, 1, 0);
        BlockState upperExisting = level.getBlockState(upperPosition.getX(), upperPosition.getY(), upperPosition.getZ());
        if (!upperExisting.isReplaceable()) {
            return false;
        }

        Direction facing = player.getHorizontalDirection();
        boolean powered = level.hasNeighborSignal(blockPosition) || level.hasNeighborSignal(upperPosition);
        BlockState lowerState = blockState
                .withTrait(BlockTraits.CARDINAL_DIRECTION, facing.rotateClockwise().getCardinalDirection())
                .withTrait(BlockTraits.IS_DOOR_HINGE, isRightHinge(level, blockPosition, facing, clickPosition))
                .withTrait(BlockTraits.HAS_NEIGHBOR_SIGNAL, powered)
                .withTrait(BlockTraits.IS_OPEN, powered)
                .withTrait(BlockTraits.IS_UPPER_BLOCK, false);

        if (!level.setBlockState(blockPosition, lowerState, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE)) {
            return false;
        }

        level.setBlockState(upperPosition, lowerState.withTrait(BlockTraits.IS_UPPER_BLOCK, true));
        return true;
    }

    private static boolean isRightHinge(Level level, Vector3i position, Direction facing, Vector3f click) {
        Vector3i above = Direction.UP.relative(position);
        Direction left = facing.rotateCounterClockwise();
        Direction right = facing.rotateClockwise();
        int solidBalance = (isFullBlock(level, left.relative(position)) ? -1 : 0)
                + (isFullBlock(level, left.relative(above)) ? -1 : 0)
                + (isFullBlock(level, right.relative(position)) ? 1 : 0)
                + (isFullBlock(level, right.relative(above)) ? 1 : 0);
        boolean doorLeft = isLowerDoor(level.getBlockState(left.relative(position)));
        boolean doorRight = isLowerDoor(level.getBlockState(right.relative(position)));
        if (doorLeft && !doorRight || solidBalance > 0) {
            return true;
        }

        if (doorRight && !doorLeft || solidBalance < 0) {
            return false;
        }

        int stepX = facing.getStepX();
        int stepZ = facing.getStepZ();
        boolean leftHinge = (stepX >= 0 || click.getZ() >= 0.5f) && (stepX <= 0 || click.getZ() <= 0.5f)
                && (stepZ >= 0 || click.getX() <= 0.5f) && (stepZ <= 0 || click.getX() >= 0.5f);
        return !leftHinge;
    }

    private static boolean isFullBlock(Level level, Vector3i position) {
        return BlockSupport.isCollisionShapeFullBlock(level, position);
    }

    private static boolean isLowerDoor(BlockState state) {
        return DoorBlockHandlers.isDoor(state) && !state.ensureTrait(BlockTraits.IS_UPPER_BLOCK);
    }
}
