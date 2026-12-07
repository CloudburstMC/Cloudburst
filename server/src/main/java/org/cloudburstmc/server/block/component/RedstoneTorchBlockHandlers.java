package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.*;

@UtilityClass
public class RedstoneTorchBlockHandlers {

    private static final int TOGGLE_DELAY = 2;
    private static final int RECENT_TOGGLE_TICKS = 60;
    private static final int MAX_RECENT_TOGGLES = 8;
    private static final int RESTART_DELAY = 160;

    private static final Map<Level, Deque<Toggle>> RECENT_TOGGLES = Collections.synchronizedMap(new WeakHashMap<>());

    public static final TickBlockHandler ON_TICK = (block, _) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean neighborSignal = hasNeighborSignal(level, position, state);
        forgetOldToggles(level);

        if (isLit(state)) {
            if (neighborSignal) {
                if (!RedstoneEvents.callBinaryRedstoneChange(block, false)) {
                    return;
                }
                level.setBlockState(position, withLit(state, false), BlockUpdateFlags.DEFAULT);
                if (isToggledTooFrequently(level, position, true)) {
                    level.playSound(position, SoundTypes.RANDOM_FIZZ);
                    level.scheduleUpdate(position, state.getType(), RESTART_DELAY);
                }
            }
        } else if (!neighborSignal && !isToggledTooFrequently(level, position, false) && RedstoneEvents.callBinaryRedstoneChange(block, true)) {
            level.setBlockState(position, withLit(state, true), BlockUpdateFlags.DEFAULT);
        }
    };

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, _, _) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        if (isLit(block.getState()) == hasNeighborSignal(level, position, block.getState()) && !level.willUpdateThisTick(position, block.getState().getType())) {
            level.scheduleUpdate(position, block.getState().getType(), TOGGLE_DELAY);
        }
    };

    public static final BlockAddedHandler ON_ADDED = (block, _, _) -> notifyNeighbors(block);

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (!movedByPiston) {
            notifyNeighbors(block);
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = _ -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) -> {
        BlockState state = block.getState();
        return isLit(state) && direction != TorchBlockHandlers.attachedDirection(state).getOpposite() ? SignalGetter.MAX_SIGNAL : 0;
    };

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            direction == Direction.DOWN ? GET_REDSTONE_SIGNAL.execute(block, direction) : 0;

    private static boolean hasNeighborSignal(Level level, Vector3i position, BlockState state) {
        Direction attached = TorchBlockHandlers.attachedDirection(state);
        return level.hasSignal(attached.relative(position), attached);
    }

    private static void notifyNeighbors(Block block) {
        for (Direction direction : Direction.values()) {
            block.getLevel().updateNeighborsAt(direction.relative(block.getPosition()), block.getState().getType());
        }
    }

    private static boolean isLit(BlockState state) {
        return CloudBlockRegistry.get().requireVariants(state.getType()).isOn(state);
    }

    private static BlockState withLit(BlockState state, boolean lit) {
        return CloudBlockRegistry.get().requireVariants(state.getType()).with(state, lit);
    }

    private static void forgetOldToggles(Level level) {
        Deque<Toggle> toggles = RECENT_TOGGLES.get(level);
        if (toggles != null) {
            long now = level.getGameTime();
            toggles.removeIf(toggle -> now - toggle.time() > RECENT_TOGGLE_TICKS);
        }
    }

    private static boolean isToggledTooFrequently(Level level, Vector3i position, boolean add) {
        Deque<Toggle> toggles = RECENT_TOGGLES.computeIfAbsent(level, _ -> new ArrayDeque<>());
        if (add) {
            toggles.addLast(new Toggle(position, level.getGameTime()));
        }

        int count = 0;
        for (Toggle toggle : toggles) {
            if (toggle.position().equals(position) && ++count >= MAX_RECENT_TOGGLES) {
                return true;
            }
        }

        return false;
    }

    private record Toggle(Vector3i position, long time) {
    }
}
