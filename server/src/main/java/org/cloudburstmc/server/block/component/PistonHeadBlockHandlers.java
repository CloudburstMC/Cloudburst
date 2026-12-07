package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.Pistons;
import org.cloudburstmc.server.blockentity.MovingBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

@UtilityClass
public class PistonHeadBlockHandlers {

    private static final float PLATFORM_DEPTH = 4 / 16f;
    private static final float ARM_MIN = 6 / 16f;
    private static final float ARM_MAX = 10 / 16f;
    private static final float ARM_DEPTH = 20 / 16f;
    private static final float SHORT_ARM_DEPTH = 1;

    public static final BlockShapeHandler GET_OUTLINE_SHAPE = (state, context) -> shape(Pistons.pushDirection(state), false);

    public static final CollisionShapeHandler GET_COLLISION_SHAPE = (state, context, entity) -> shape(Pistons.pushDirection(state), false);

    public static VoxelShape shape(Direction push, boolean shortArm) {
        float[] platform = box(push, 0, 1, 0, PLATFORM_DEPTH);
        float[] arm = box(push, ARM_MIN, ARM_MAX, PLATFORM_DEPTH, shortArm ? SHORT_ARM_DEPTH : ARM_DEPTH);
        float[] boxes = new float[12];
        System.arraycopy(platform, 0, boxes, 0, 6);
        System.arraycopy(arm, 0, boxes, 6, 6);
        return CloudVoxelShapes.fromBoxes(boxes);
    }

    public static PickBlockHandler pickBlock(Pistons.PistonType piston) {
        return block -> piston.base().asItem().map(ItemStack::from).orElse(ItemStack.EMPTY);
    }

    public static SurviveBlockHandler canSurvive(Pistons pistons) {
        return block -> {
            Vector3i basePosition = basePosition(block);
            Level level = block.getLevel();
            if (isFittingBase(pistons, block, basePosition)) {
                return true;
            }

            return pistons.isMovingBlock(level.getBlockState(basePosition))
                    && level.getBlockEntity(basePosition) instanceof MovingBlockEntity moving
                    && moving.getDirection() == Pistons.pushDirection(block.getState());
        };
    }

    public static ShapeUpdateHandler updateShape(Pistons pistons) {
        SurviveBlockHandler canSurvive = canSurvive(pistons);
        return (block, direction, neighbor) ->
                direction.getOpposite() == Pistons.pushDirection(block.getState()) && !canSurvive.execute(block)
                        ? BlockStates.AIR
                        : block.getState();
    }

    public static NeighborBlockHandler neighborChanged(Pistons pistons) {
        SurviveBlockHandler canSurvive = canSurvive(pistons);
        return (block, source, movedByPiston) -> {
            if (canSurvive.execute(block)) {
                block.getLevel().neighborChanged(basePosition(block), source);
            }
        };
    }

    public static BlockDestroyHandler destroy(Pistons pistons) {
        return (block, cause) -> {
            Vector3i basePosition = basePosition(block);
            if (cause instanceof Player player && player.isCreative()
                    && isFittingBase(pistons, block, basePosition) && block.getLevel() instanceof CloudLevel level) {
                level.destroyBlock(basePosition, false);
            }
            DefaultBlockHandlers.ON_DESTROY.execute(block, cause);
        };
    }

    public static BlockRemovedHandler remove(Pistons pistons) {
        return (block, movedByPiston) -> {
            Vector3i basePosition = basePosition(block);
            if (isFittingBase(pistons, block, basePosition) && block.getLevel() instanceof CloudLevel level) {
                level.destroyBlock(basePosition, true);
            }
        };
    }

    private static boolean isFittingBase(Pistons pistons, Block head, Vector3i basePosition) {
        BlockState base = head.getLevel().getBlockState(basePosition);
        Pistons.PistonType piston = pistons.byHead(head.getState().getType());
        return piston != null
                && base.getType() == piston.base()
                && Pistons.isExtended(head.getLevel(), basePosition)
                && Pistons.pushDirection(base) == Pistons.pushDirection(head.getState());
    }

    private static float[] box(Direction push, float crossMin, float crossMax, float depthMin, float depthMax) {
        float front = push.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - depthMax : depthMin;
        float back = push.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - depthMin : depthMax;
        return switch (push.getAxis()) {
            case X -> new float[]{front, crossMin, crossMin, back, crossMax, crossMax};
            case Y -> new float[]{crossMin, front, crossMin, crossMax, back, crossMax};
            case Z -> new float[]{crossMin, crossMin, front, crossMax, crossMax, back};
        };
    }

    private static Vector3i basePosition(Block head) {
        return Pistons.pushDirection(head.getState()).getOpposite().relative(head.getPosition());
    }
}
