package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.block.BlockGrowth;

import java.util.List;
import java.util.random.RandomGenerator;

@UtilityClass
public class StemBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, _, _, _, _) -> state;

    public static final SurviveBlockHandler CAN_SURVIVE = VegetationBlockHandlers.supportedBy(BlockTags.SUPPORTS_STEM_CROPS);

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        BlockState state = block.getState();
        boolean lostFruit = hasFruit(state) && direction == state.ensureTrait(BlockTraits.FACING_DIRECTION) && neighbor.getState().getType() != block.requireComponent(BlockComponents.STEM_FRUIT);
        return lostFruit ? state.withTrait(BlockTraits.FACING_DIRECTION, Direction.DOWN) : state;
    };

    public static final TickBlockHandler ON_RANDOM_TICK = (block, random) -> {
        BlockState state = block.getState();
        if (!block.requireComponent(BlockComponents.CROP_GROWTH).isMature(state)) {
            CropBlockHandlers.growNaturally(block, block, random);
            return;
        }

        if (!hasFruit(state) && canBearFruit(block, random)) {
            bearFruit(block, random);
        }
    };

    public static final FertilizeBlockHandler FERTILIZE = (block, player, random) -> {
        FertilizationResult stem = CropBlockHandlers.FERTILIZE.execute(block, player, random);
        if (stem.changes().isEmpty()) {
            return stem;
        }

        BlockState grown = stem.changes().getFirst().getState();
        boolean mature = grown.getType() == block.getState().getType() && block.requireComponent(BlockComponents.CROP_GROWTH).isMature(grown);
        if (!mature || !canBearFruit(block, random)) {
            return stem;
        }

        Direction direction = Direction.Plane.HORIZONTAL.random(random);
        Block target = fruitTarget(block, direction);
        if (target == null) {
            return stem;
        }

        FertilizationResult fruit = BlockGrowth.fertilize(target, fruitState(block));
        if (fruit.changes().isEmpty()) {
            return stem;
        }

        BlockCapture attached = new BlockCapture(block, grown.withTrait(BlockTraits.FACING_DIRECTION, direction));
        return new FertilizationResult(List.of(fruit.changes().getFirst(), attached), List.of());
    };

    private static boolean hasFruit(BlockState state) {
        return state.ensureTrait(BlockTraits.FACING_DIRECTION).getAxis().isHorizontal();
    }

    private static boolean canBearFruit(Block stem, RandomGenerator random) {
        CropGrowth growth = stem.requireComponent(BlockComponents.CROP_GROWTH);
        return CropBlockHandlers.hasLight(stem, growth.minimumLight()) && CropBlockHandlers.passesGrowthChance(stem, growth, random);
    }

    private static void bearFruit(Block stem, RandomGenerator random) {
        BlockState state = stem.getState();
        Direction direction = Direction.Plane.HORIZONTAL.random(random);
        Block target = fruitTarget(stem, direction);
        if (target != null && BlockGrowth.grow(target, fruitState(stem), BlockUpdateFlags.DEFAULT) && stem.getLevel().getBlockState(stem.getPosition()) == state) {
            stem.set(state.withTrait(BlockTraits.FACING_DIRECTION, direction));
        }
    }

    private static @Nullable Block fruitTarget(Block stem, Direction direction) {
        Block target = stem.getLevel().getLoadedBlock(direction.relative(stem.getPosition()));
        if (target == null || target.getState().getType() != BlockTypes.AIR || !target.getLiquid().isEmpty()) {
            return null;
        }

        return target.getRelativeState(0, -1, 0).is(BlockTags.SUPPORTS_STEM_FRUIT) ? target : null;
    }

    private static BlockState fruitState(Block stem) {
        return stem.requireComponent(BlockComponents.STEM_FRUIT).getDefaultState();
    }
}
