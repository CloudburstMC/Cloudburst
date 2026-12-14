package org.cloudburstmc.server.level.tree;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.TreeGrowthResult;
import org.cloudburstmc.api.block.component.TreeGrower;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.List;
import java.util.random.RandomGenerator;

public record ConfiguredTreeGrower(List<WeightedTree> trees, List<WeightedTree> megaTrees, List<WeightedTree> flowerTrees, int minimumHeight, boolean requiresDryBlockAbove) implements TreeGrower {

    public ConfiguredTreeGrower {
        trees = List.copyOf(trees);
        megaTrees = List.copyOf(megaTrees);
        flowerTrees = List.copyOf(flowerTrees);

        if (trees.isEmpty() && megaTrees.isEmpty()) {
            throw new IllegalArgumentException("A grower requires at least one tree");
        }

        if (minimumHeight < 0) {
            throw new IllegalArgumentException("Minimum tree height cannot be negative");
        }
    }

    @Override
    public boolean canGrow(Block block) {
        if (block.getPosition().getY() + this.minimumHeight >= block.getLevel().getMaxHeight() || this.trees.isEmpty() && this.squareOrigin(block) == null) {
            return false;
        }

        if (this.requiresDryBlockAbove) {
            Block above = block.getLevel().getLoadedBlock(block.getPosition().add(0, 1, 0));
            return above != null && above.getLiquid().isEmpty();
        }

        return true;
    }

    @Override
    public @Nullable TreeGrowthResult grow(Block block, RandomGenerator random) {
        TreeConfiguration mega = select(this.megaTrees, random);
        if (mega != null) {
            Vector3i origin = this.squareOrigin(block);
            if (origin != null) {
                return mega.grow(block, origin, List.of(origin, origin.add(1, 0, 0), origin.add(0, 0, 1), origin.add(1, 0, 1)), random);
            }
        }

        List<WeightedTree> candidates = !this.flowerTrees.isEmpty() && this.hasFlowers(block) ? this.flowerTrees : this.trees;
        TreeConfiguration tree = select(candidates, random);
        return tree == null ? null : tree.grow(block, block.getPosition(), List.of(block.getPosition()), random);
    }

    private @Nullable Vector3i squareOrigin(Block block) {
        for (int x = 0; x >= -1; x--) {
            for (int z = 0; z >= -1; z--) {
                Vector3i origin = block.getPosition().add(x, 0, z);
                if (this.sameSapling(block, origin) && this.sameSapling(block, origin.add(1, 0, 0)) && this.sameSapling(block, origin.add(0, 0, 1)) && this.sameSapling(block, origin.add(1, 0, 1))) {
                    return origin;
                }
            }
        }

        return null;
    }

    private boolean sameSapling(Block source, Vector3i position) {
        Block block = source.getLevel().getLoadedBlock(position);
        return block != null && block.getState().getType() == source.getState().getType();
    }

    private boolean hasFlowers(Block block) {
        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    Block nearby = block.getLevel().getLoadedBlock(block.getPosition().add(x, y, z));
                    if (nearby != null && nearby.getState().is(BlockTags.FLOWERS)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static @Nullable TreeConfiguration select(List<WeightedTree> trees, RandomGenerator random) {
        if (trees.isEmpty()) {
            return null;
        }

        int total = trees.stream().mapToInt(WeightedTree::weight).reduce(0, Math::addExact);
        int value = random.nextInt(total);
        for (WeightedTree tree : trees) {
            value -= tree.weight();
            if (value < 0) {
                return tree.configuration();
            }
        }

        throw new IllegalStateException("Invalid tree weights");
    }
}
