package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.vehicle.ContainerMinecart;
import org.cloudburstmc.api.entity.vehicle.Minecart;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.RailConnector;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.Set;
import java.util.function.Predicate;

@UtilityClass
public class DetectorRailBlockHandlers {

    private static final int PRESSED_CHECK_PERIOD = 20;
    private static final float SEARCH_INSET = 0.2f;

    public static final BlockAddedHandler ON_ADDED = (block, oldState, movedByPiston) -> {
        if (!CloudBlockRegistry.get().sameBlock(oldState.getType(), block.getState().getType())) {
            checkPressed(block, RailBlockHandlers.updateState(block));
        }
    };

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = RailBlockHandlers.neighborChanged((block, source, movedByPiston) -> {
    });

    public static final EntityInsideBlockHandler ON_ENTITY_INSIDE = (block, entity, precise) -> {
        if (!isPowered(block.getState())) {
            checkPressed(block, block.getState());
        }
    };

    public static final TickBlockHandler ON_TICK = (block, random) -> {
        if (isPowered(block.getState())) {
            checkPressed(block, block.getState());
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            isPowered(block.getState()) && direction == Direction.UP ? SignalGetter.MAX_SIGNAL : 0;

    public static final AnalogOutputHandler GET_ANALOG_OUTPUT_SIGNAL = (block, direction) -> {
        if (!isPowered(block.getState())) {
            return 0;
        }

        return minecarts(block.getLevel(), block.getPosition(), entity -> entity instanceof ContainerMinecart && entity.isAlive()).stream()
                .findFirst()
                .map(entity -> AnalogOutputHandlers.containerSignal(((ContainerMinecart) entity).getInventory()))
                .orElse(0);
    };

    private static void checkPressed(Block block, BlockState state) {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        if (!RailBlockHandlers.CAN_SURVIVE.execute(block) || level.getBlockState(position).getType() != state.getType()) {
            return;
        }

        boolean wasPressed = isPowered(state);
        boolean shouldBePressed = !minecarts(level, position, entity -> true).isEmpty();
        if (wasPressed != shouldBePressed && !RedstoneEvents.callBinaryRedstoneChange(level, position, shouldBePressed)) {
            return;
        }

        if (shouldBePressed != wasPressed) {
            BlockState updated = state.withTrait(BlockTraits.IS_POWERED, shouldBePressed);
            level.setBlockState(position, updated, BlockUpdateFlags.DEFAULT);
            updatePowerToConnected(level, position, updated);
            level.updateNeighborsAt(position, state.getType());
            level.updateNeighborsAt(Direction.DOWN.relative(position), state.getType());
        }

        if (shouldBePressed) {
            level.scheduleUpdate(position, state.getType(), PRESSED_CHECK_PERIOD);
        }

        level.updateNeighbourForOutputSignal(position, state.getType());
    }

    private static void updatePowerToConnected(Level level, Vector3i position, BlockState state) {
        for (Vector3i connection : RailConnector.connections(position, state)) {
            level.neighborChanged(connection, level.getBlockState(connection).getType());
        }
    }

    private static Set<? extends Entity> minecarts(Level level, Vector3i position, Predicate<Entity> filter) {
        BoundingBox searchBox = new BoundingBox(
                position.getX() + SEARCH_INSET, position.getY(), position.getZ() + SEARCH_INSET,
                position.getX() + 1 - SEARCH_INSET, position.getY() + 1 - SEARCH_INSET, position.getZ() + 1 - SEARCH_INSET);
        return level.getNearbyEntities(searchBox, entity -> entity instanceof Minecart && filter.test(entity));
    }

    private static boolean isPowered(BlockState state) {
        return state.ensureTrait(BlockTraits.IS_POWERED);
    }
}
