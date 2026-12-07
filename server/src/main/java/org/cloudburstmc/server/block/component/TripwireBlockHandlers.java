package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.block.trait.BooleanBlockTrait;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.block.util.TripwireCalculator;

import java.util.Collection;
import java.util.List;

@UtilityClass
public class TripwireBlockHandlers {

    private static final int RECHECK_PERIOD = 10;
    private static final float ATTACHED_MIN_Y = 1 / 16f;
    private static final float ATTACHED_MAX_Y = 2.5f / 16f;
    private static final float DETACHED_MAX_Y = 8 / 16f;

    public static final BlockLootHandler GET_LOOT = (block, context) -> List.of(ItemStack.builder().itemType(ItemTypes.STRING).amount(1).build());

    public static final PickBlockHandler GET_PICK_BLOCK = (block) -> ItemStack.builder().itemType(ItemTypes.STRING).amount(1).build();

    public static PlacementStateHandler resolvePlacementState(TripwireCalculator tripwire) {
        return (state, block, player, face, click) -> {
            Level level = block.getLevel();
            Vector3i position = block.getPosition();
            BlockState placed = state.withTrait(BlockTraits.IS_SUSPENDED, !PlacementSupport.hasFloorSupport(level, position));
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                placed = placed.withTrait(connection(direction), tripwire.shouldConnectTo(level.getBlockState(direction.relative(position)), direction));
            }

            return placed;
        };
    }

    public static ShapeUpdateHandler updateShape(TripwireCalculator tripwire) {
        return (block, direction, neighbor) -> {
            BlockState state = block.getState();
            if (direction.getAxis().isHorizontal()) {
                return state.withTrait(connection(direction), tripwire.shouldConnectTo(neighbor.getState(), direction));
            }

            return direction == Direction.DOWN
                    ? state.withTrait(BlockTraits.IS_SUSPENDED, !PlacementSupport.hasFloorSupport(block.getLevel(), block.getPosition()))
                    : state;
        };
    }

    public static ComplexBlockHandler placed(TripwireCalculator tripwire) {
        return block -> tripwire.updateSource(block.getLevel(), block.getPosition(), block.getState());
    }

    public static BlockRemovedHandler remove(TripwireCalculator tripwire) {
        return (block, movedByPiston) -> {
            if (!movedByPiston) {
                tripwire.updateSource(block.getLevel(), block.getPosition(), block.getState().withTrait(BlockTraits.IS_POWERED, true));
            }
        };
    }

    public static final BlockDestroyHandler ON_DESTROY = (block, cause) -> {
        if (cause instanceof Player player && player.getInventory().getSelectedItem().getType() == ItemTypes.SHEARS) {
            block.set(block.getState().withTrait(BlockTraits.IS_DISARMED, true), BlockUpdateFlags.NONE);
        }

        DefaultBlockHandlers.ON_DESTROY.execute(block, cause);
    };

    public static EntityInsideBlockHandler entityInside(TripwireCalculator tripwire) {
        return (block, entity, precise) -> {
            if (!isPowered(block.getState()) && !block.getLevel().isUpdateScheduled(block.getPosition(), block.getState().getType())) {
                checkPressed(tripwire, block.getLevel(), block.getPosition(), List.of(entity));
            }
        };
    }

    public static TickBlockHandler tick(TripwireCalculator tripwire) {
        return (block, random) -> {
            Level level = block.getLevel();
            Vector3i position = block.getPosition();
            BlockState state = level.getBlockState(position);
            if (isPowered(state)) {
                checkPressed(tripwire, level, position, level.getNearbyEntities(bounds(position, state)));
            }
        };
    }

    private static void checkPressed(TripwireCalculator tripwire, Level level, Vector3i position, Collection<? extends Entity> entities) {
        BlockState state = level.getBlockState(position);
        boolean wasPressed = isPowered(state);
        boolean shouldBePressed = entities.stream().anyMatch(entity -> !isIgnoringBlockTriggers(entity));
        if (shouldBePressed != wasPressed) {
            state = state.withTrait(BlockTraits.IS_POWERED, shouldBePressed);
            level.setBlockState(position, state, BlockUpdateFlags.DEFAULT);
            tripwire.updateSource(level, position, state);
        }

        if (shouldBePressed) {
            level.scheduleUpdate(position, state.getType(), RECHECK_PERIOD);
        } else if (wasPressed) {
            level.scheduleUpdate(position, state.getType(), 1);
        }
    }

    private static BooleanBlockTrait connection(Direction direction) {
        return switch (direction) {
            case NORTH -> BlockTraits.CONNECTION_NORTH;
            case EAST -> BlockTraits.CONNECTION_EAST;
            case SOUTH -> BlockTraits.CONNECTION_SOUTH;
            case WEST -> BlockTraits.CONNECTION_WEST;
            default -> throw new IllegalArgumentException("No tripwire connection for " + direction);
        };
    }

    private static BoundingBox bounds(Vector3i position, BlockState state) {
        boolean attached = state.ensureTrait(BlockTraits.IS_ATTACHED);
        float minY = attached ? ATTACHED_MIN_Y : 0f;
        float maxY = attached ? ATTACHED_MAX_Y : DETACHED_MAX_Y;
        return new BoundingBox(position.getX(), position.getY() + minY, position.getZ(),
                position.getX() + 1, position.getY() + maxY, position.getZ() + 1);
    }

    private static boolean isIgnoringBlockTriggers(Entity entity) {
        return entity instanceof Player player && player.isSpectator();
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_POWERED);
    }
}
