package org.cloudburstmc.server.block.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.FertilizeBlockHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.block.component.TreeGrower;
import org.cloudburstmc.server.block.BlockGrowth;

import java.util.List;
import java.util.random.RandomGenerator;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class SaplingBlockHandlers {

    public static final FertilizeBlockHandler FERTILIZE = (block, _, random) -> fertilize(block, random);

    public static final TickBlockHandler ON_RANDOM_TICK = (block, random) -> {
        if (block.getLevel().getFullLight(block.getPosition().add(0, 1, 0)) >= 9 && random.nextInt(7) == 0) {
            advance(block, random);
        }
    };

    public static void advance(Block block, RandomGenerator random) {
        if (hasGrowthStage(block) && !block.getState().ensureTrait(BlockTraits.HAS_AGE)) {
            block.set(block.getState().withTrait(BlockTraits.HAS_AGE, true));
            return;
        }

        TreeGrowthResult tree = block.requireComponent(BlockComponents.TREE_GROWER).grow(block, random);
        if (tree != null) {
            BlockGrowth.growTree(block, tree);
        }
    }

    public static FertilizationResult fertilize(Block block, RandomGenerator random) {
        TreeGrower grower = block.requireComponent(BlockComponents.TREE_GROWER);
        if (!grower.canGrow(block)) {
            return FertilizationResult.none();
        }

        if (random.nextFloat() >= 0.45) {
            return FertilizationResult.unchanged();
        }

        if (hasGrowthStage(block) && !block.getState().ensureTrait(BlockTraits.HAS_AGE)) {
            return new FertilizationResult(List.of(new BlockCapture(block, block.getState().withTrait(BlockTraits.HAS_AGE, true))), List.of());
        }

        TreeGrowthResult tree = grower.grow(block, random);
        return tree == null ? FertilizationResult.unchanged() : new FertilizationResult(tree.changes(), List.of(), true, tree.type());
    }

    private static boolean hasGrowthStage(Block block) {
        return block.getState().getType().getTraits().contains(BlockTraits.HAS_AGE);
    }
}
