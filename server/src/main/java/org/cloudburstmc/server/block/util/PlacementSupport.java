package org.cloudburstmc.server.block.util;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.SupportType;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.Arrays;
import java.util.Comparator;

@UtilityClass
public class PlacementSupport {

    private static final double NEAR_DISTANCE = 1.5;
    private static final double STANDING_TOLERANCE = 1.0E-3;

    public static boolean hasFloorSupport(Level level, Vector3i pos) {
        return hasFaceSupport(level, pos, Direction.UP, SupportType.FULL);
    }

    public static boolean hasCenterFaceSupport(Level level, Vector3i pos, Direction face) {
        return hasFaceSupport(level, pos, face, SupportType.CENTER);
    }

    public static boolean hasFullFaceSupport(Level level, Vector3i pos, Direction face) {
        return hasFaceSupport(level, pos, face, SupportType.FULL);
    }

    public static boolean hasFaceSupport(Level level, Vector3i pos, Direction face, SupportType supportType) {
        Vector3i supportPos = supportPosition(pos, face);
        BlockState support = level.getBlockState(supportPos.getX(), supportPos.getY(), supportPos.getZ());
        return support != BlockStates.AIR && BlockSupport.isFaceSturdy(level, supportPos, face, supportType);
    }

    public static Vector3i supportPosition(Vector3i pos, Direction face) {
        return face.getOpposite().relative(pos);
    }

    public static Direction[] nearestLookingDirections(@Nullable Entity entity, Direction face) {
        Direction[] directions = Direction.values();
        if (entity != null) {
            Vector3f look = entity.getDirectionVector();
            Arrays.sort(directions, Comparator.comparingDouble((Direction direction) -> -look.dot(direction.getUnitVector().toFloat())));
        }

        Direction clicked = face.getOpposite();
        int index = Arrays.asList(directions).indexOf(clicked);
        System.arraycopy(directions, 0, directions, 1, index);
        directions[0] = clicked;
        return directions;
    }

    public static Direction facingToward(Entity entity, Vector3i position) {
        Vector3f feet = entity.getPosition();
        if (Math.abs(feet.getX() - (position.getX() + 0.5)) < NEAR_DISTANCE && Math.abs(feet.getZ() - (position.getZ() + 0.5)) < NEAR_DISTANCE) {
            if (feet.getY() - position.getY() > STANDING_TOLERANCE) {
                return Direction.UP;
            }

            if (feet.getY() + entity.getEyeHeight() < position.getY()) {
                return Direction.DOWN;
            }
        }

        return entity.getHorizontalDirection().getOpposite();
    }
}
