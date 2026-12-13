package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.PlacementTargetHandler;
import org.cloudburstmc.api.block.component.ReplaceBlockHandler;
import org.cloudburstmc.api.block.data.Slab;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.api.util.data.SlabType;
import org.cloudburstmc.server.block.BlockPlacementTargets;
import org.cloudburstmc.server.block.SlabFamily;

@UtilityClass
public class SlabBlockHandlers {

    public static PlacementTargetHandler target(SlabFamily family) {
        return (state, adjacent, context) -> {
            Block clicked = context.clickedBlock();
            if (context.clickedFace() == Direction.UP && isBottomSlab(clicked, family)) {
                Block below = clicked.getLevel().getLoadedBlock(clicked.getPosition().sub(0, 1, 0));
                if (below != null && isBottomSlab(below, family) && below.requireComponent(BlockComponents.CAN_BE_REPLACED).execute(below, state, context)) {
                    return new BlockPlacementTarget(below, Direction.UP);
                }
            }

            return BlockPlacementTargets.defaultTarget(state, adjacent, context);
        };
    }

    public static PlacementStateHandler placement(SlabFamily family) {
        return (state, block, _, face, click) -> {
            BlockState existing = block.getState();
            if (existing.getType() == family.single()) {
                return existing.getData(Slab.class).orElseThrow().withType(SlabType.DOUBLE);
            }

            SlabSlot slot = face == Direction.DOWN || face != Direction.UP && click.getY() > 0.5f ? SlabSlot.TOP : SlabSlot.BOTTOM;
            return state.withTrait(BlockTraits.SLAB_SLOT, slot);
        };
    }

    public static ReplaceBlockHandler replacement(SlabFamily family) {
        return (block, replacement, context) -> {
            BlockState existing = block.getState();
            if (existing.getType() != family.single() || replacement.getType() != family.single()) {
                return false;
            }

            if (!block.getPosition().equals(context.clickedBlock().getPosition())) {
                return true;
            }

            boolean above = context.clickPosition().getY() > 0.5f;
            Direction face = context.clickedFace();
            return existing.ensureTrait(BlockTraits.SLAB_SLOT) == SlabSlot.BOTTOM
                    ? face == Direction.UP || above && face.getAxis().isHorizontal()
                    : face == Direction.DOWN || !above && face.getAxis().isHorizontal();
        };
    }

    private static boolean isBottomSlab(Block block, SlabFamily family) {
        BlockState state = block.getState();
        return state.getType() == family.single() && state.ensureTrait(BlockTraits.SLAB_SLOT) == SlabSlot.BOTTOM;
    }
}
