package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.ComplexBlockHandler;
import org.cloudburstmc.api.block.component.EntityInsideBlockHandler;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.blockentity.HopperBlockEntity;

@UtilityClass
public class HopperBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) -> state
            .withTrait(BlockTraits.FACING_DIRECTION, face.getAxis() == Direction.Axis.Y ? Direction.DOWN : face.getOpposite())
            .withTrait(BlockTraits.IS_TOGGLED, false);

    public static final ComplexBlockHandler ON_PLACED = HopperBlockHandlers::checkPoweredState;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> checkPoweredState(block);

    public static final EntityInsideBlockHandler ON_ENTITY_INSIDE = (block, entity, precise) -> {
        if (entity instanceof DroppedItem item && block.getLevel().getBlockEntity(block.getPosition()) instanceof HopperBlockEntity hopper) {
            hopper.entityInside(item);
        }
    };

    public static boolean isEnabled(BlockState state) {
        return !state.ensureTrait(BlockTraits.IS_TOGGLED);
    }

    private static void checkPoweredState(Block block) {
        BlockState state = block.getState();
        boolean shouldBeOn = !block.getLevel().hasNeighborSignal(block.getPosition());
        if (shouldBeOn != isEnabled(state)) {
            block.getLevel().setBlockState(block.getPosition(), state.withTrait(BlockTraits.IS_TOGGLED, !shouldBeOn), BlockUpdateFlags.CLIENTS);
        }
    }
}
