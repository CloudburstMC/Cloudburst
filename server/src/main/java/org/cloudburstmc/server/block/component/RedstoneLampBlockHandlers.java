package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

@UtilityClass
public class RedstoneLampBlockHandlers {

    private static final int TURN_OFF_DELAY = 4;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            withLit(state, block.getLevel().hasNeighborSignal(block.getPosition()));

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean lit = isLit(state);
        if (lit == level.hasNeighborSignal(position)) {
            return;
        }

        if (lit) {
            level.scheduleUpdate(position, state.getType(), TURN_OFF_DELAY);
        } else if (RedstoneEvents.callBinaryRedstoneChange(block, true)) {
            level.setBlockState(position, withLit(state, true), BlockUpdateFlags.CLIENTS);
        }
    };

    public static final TickBlockHandler ON_TICK = (block, random) -> {
        BlockState state = block.getState();
        if (isLit(state) && !block.getLevel().hasNeighborSignal(block.getPosition()) && RedstoneEvents.callBinaryRedstoneChange(block, false)) {
            block.getLevel().setBlockState(block.getPosition(), withLit(state, false), BlockUpdateFlags.CLIENTS);
        }
    };

    private static boolean isLit(BlockState state) {
        return CloudBlockRegistry.get().requireVariants(state.getType()).isOn(state);
    }

    private static BlockState withLit(BlockState state, boolean lit) {
        return CloudBlockRegistry.get().requireVariants(state.getType()).with(state, lit);
    }
}
