package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.ShapeUpdateHandler;
import org.cloudburstmc.api.block.trait.BooleanBlockTrait;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockSupport;

@UtilityClass
public class BarBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, clickPosition) ->
            resolveConnections(block.getLevel(), block.getPosition(), state);

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> direction.getAxis().isHorizontal()
            ? block.getState().withTrait(connectionTrait(direction), connectsTo(block.getLevel(), neighbor.getPosition(), direction))
            : block.getState();

    public static BlockState resolveConnections(Level level, Vector3i position, BlockState state) {
        BlockState resolved = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            resolved = resolved.withTrait(connectionTrait(direction), connectsTo(level, direction.relative(position), direction));
        }
        return resolved;
    }

    public static boolean connectsTo(BlockState neighbor, boolean faceSturdy) {
        return neighbor.is(BlockTags.BARS) || neighbor.is(BlockTags.GLASS_PANES) || neighbor.is(BlockTags.WALLS)
                || faceSturdy && BlockConnectionSupport.allowsSturdyFaceConnection(neighbor);
    }

    private static boolean connectsTo(Level level, Vector3i neighborPosition, Direction direction) {
        BlockState neighbor = level.getBlockState(neighborPosition);
        boolean faceSturdy = BlockSupport.isFaceSturdy(level, neighborPosition, direction.getOpposite());
        return connectsTo(neighbor, faceSturdy);
    }

    private static BooleanBlockTrait connectionTrait(Direction direction) {
        return switch (direction) {
            case NORTH -> BlockTraits.CONNECTION_NORTH;
            case EAST -> BlockTraits.CONNECTION_EAST;
            case SOUTH -> BlockTraits.CONNECTION_SOUTH;
            case WEST -> BlockTraits.CONNECTION_WEST;
            default -> throw new IllegalArgumentException("Bar connections require a horizontal direction: " + direction);
        };
    }
}
