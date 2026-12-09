package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Ability;
import org.cloudburstmc.math.vector.Vector3i;

@UtilityClass
public class RepeaterBlockHandlers {

    private static final DiodeBehavior BEHAVIOR = new DiodeBehavior() {

        @Override
        public int delay(BlockState state) {
            return (state.ensureTrait(BlockTraits.REPEATER_DELAY) + 1) * 2;
        }

        @Override
        public boolean isLocked(Level level, Vector3i position, BlockState state) {
            return this.alternateSignal(level, position, state) > 0;
        }

        @Override
        public boolean sideInputDiodesOnly() {
            return true;
        }
    };

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) -> {
        BlockState placed = BEHAVIOR.placementState(state, player);
        return placed.withTrait(BlockTraits.IS_LOCKED, BEHAVIOR.isLocked(block.getLevel(), block.getPosition(), placed));
    };

    public static final PlaceBlockHandler ON_PLACE = BEHAVIOR::place;

    public static final SurviveBlockHandler CAN_SURVIVE = BEHAVIOR::canSurvive;

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = BEHAVIOR.updateShape(block, direction, neighbor);
        if (state.getType() != block.getState().getType() || direction.getAxis() == DiodeBehavior.facing(state).getAxis()) {
            return state;
        }

        return state.withTrait(BlockTraits.IS_LOCKED, BEHAVIOR.isLocked(block.getLevel(), block.getPosition(), state));
    };

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        if (!player.getAbilities().get(Ability.BUILD)) {
            return UseResult.PASS;
        }

        BlockState state = block.getState();
        int delay = (state.ensureTrait(BlockTraits.REPEATER_DELAY) + 1) % (BlockTraits.REPEATER_DELAY.getRange().getEnd() + 1);
        block.getLevel().setBlockState(block.getPosition(), state.withTrait(BlockTraits.REPEATER_DELAY, delay), BlockUpdateFlags.DEFAULT);
        return UseResult.CONSUME;
    };

    public static final TickBlockHandler ON_TICK = BEHAVIOR::tick;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = BEHAVIOR::neighborChanged;

    public static final BlockAddedHandler ON_ADDED = BEHAVIOR::onAdded;

    public static final BlockRemovedHandler ON_REMOVE = BEHAVIOR::onRemove;

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = BEHAVIOR::signal;

    public static final RedstoneConnectionHandler CONNECTS_TO_REDSTONE_WIRE = (block, direction) ->
            direction != null && DiodeBehavior.facing(block.getState()).getAxis() == direction.getAxis();
}
