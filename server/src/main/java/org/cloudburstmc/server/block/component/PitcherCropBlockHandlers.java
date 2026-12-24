package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.FertilizeBlockHandler;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.server.block.BlockGrowth;

import java.util.List;

@UtilityClass
public class PitcherCropBlockHandlers {

    private static final int FIRST_TALL_STAGE = 3;

    public static final SurviveBlockHandler CAN_SURVIVE = block -> isLower(block.getState()) ? CropBlockHandlers.CAN_SURVIVE.execute(block) : isLower(block.getRelativeState(0, -1, 0));

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, _, _) -> {
        BlockState state = block.getState();
        boolean missingUpperHalf = isLower(state) && growth(block).getStage(state) >= FIRST_TALL_STAGE && !isUpper(block.getRelativeState(0, 1, 0));
        if (!missingUpperHalf && CAN_SURVIVE.execute(block)) {
            return;
        }

        if (isUpper(state)) {
            block.set(BlockStates.AIR);
        } else {
            block.getLevel().breakBlock(block.getPosition(), ItemStack.EMPTY, null, true);
        }
    };

    public static final TickBlockHandler ON_RANDOM_TICK = (block, random) -> {
        if (isLower(block.getState()) && CropBlockHandlers.passesGrowthChance(block, growth(block), random) && canGrow(block)) {
            grow(block);
        }
    };

    public static final FertilizeBlockHandler FERTILIZE = (block, _, _) -> {
        Block lower = lowerHalf(block);
        if (lower == null || !canGrow(lower)) {
            return FertilizationResult.none();
        }

        int stage = nextStage(lower);
        BlockState grown = growth(lower).withStage(lower.getState(), stage);
        FertilizationResult result = BlockGrowth.fertilize(lower, grown);
        if (result.changes().isEmpty() || stage < FIRST_TALL_STAGE) {
            return result;
        }

        BlockCapture upper = new BlockCapture(lower.up(), VegetationBlockHandlers.upperHalf(grown));
        return new FertilizationResult(List.of(upper, result.changes().getFirst()), List.of());
    };

    private static void grow(Block lower) {
        int stage = nextStage(lower);
        BlockState grown = growth(lower).withStage(lower.getState(), stage);
        if (BlockGrowth.grow(lower, grown, BlockUpdateFlags.CLIENTS) && stage >= FIRST_TALL_STAGE) {
            lower.up().set(VegetationBlockHandlers.upperHalf(grown));
        }
    }

    private static @Nullable Block lowerHalf(Block block) {
        Block lower = isLower(block.getState()) ? block : block.getRelative(0, -1, 0);
        return isLower(lower.getState()) ? lower : null;
    }

    private static boolean canGrow(Block lower) {
        CropGrowth growth = growth(lower);
        if (growth.isMature(lower.getState()) || !CropBlockHandlers.hasLight(lower, growth.minimumLight()) || lower.getPosition().getY() + 1 >= lower.getLevel().getMaxHeight()) {
            return false;
        }

        BlockType above = lower.getRelativeState(0, 1, 0).getType();
        return nextStage(lower) < FIRST_TALL_STAGE || above == BlockTypes.AIR || above == BlockTypes.PITCHER_CROP;
    }

    private static int nextStage(Block lower) {
        return growth(lower).getStage(lower.getState()) + 1;
    }

    private static CropGrowth growth(Block block) {
        return block.requireComponent(BlockComponents.CROP_GROWTH);
    }

    private static boolean isLower(BlockState state) {
        return state.getType() == BlockTypes.PITCHER_CROP && !state.ensureTrait(BlockTraits.IS_UPPER_BLOCK);
    }

    private static boolean isUpper(BlockState state) {
        return state.getType() == BlockTypes.PITCHER_CROP && state.ensureTrait(BlockTraits.IS_UPPER_BLOCK);
    }
}
