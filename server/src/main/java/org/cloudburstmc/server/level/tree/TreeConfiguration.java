package org.cloudburstmc.server.level.tree;

import lombok.Builder;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.level.TreeType;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.tree.foliage.TreeFoliagePlacer;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.random.RandomGenerator;

@Builder(toBuilder = true)
public record TreeConfiguration(TreeType type, TreeHeight height, BlockState log,
                                Function<RandomGenerator, BlockState> leaves, TreeTrunkPlacer trunk,
                                TreeFoliagePlacer foliage, TreeClearance clearance, boolean ignoreVines,
                                @Nullable TreeRootPlacer roots, @Nullable BlockState soil,
                                @Nullable BlockTagKey trunkGrowThrough,
                                List<TreeDecorator> decorators) {

    public TreeConfiguration {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(height, "height");
        Objects.requireNonNull(log, "log");
        Objects.requireNonNull(leaves, "leaves");
        Objects.requireNonNull(trunk, "trunk");
        Objects.requireNonNull(foliage, "foliage");
        Objects.requireNonNull(clearance, "clearance");
        decorators = List.copyOf(decorators);
    }

    public @Nullable TreeGrowthResult grow(Block source, Vector3i origin, List<Vector3i> saplings, RandomGenerator random) {
        TreePlacementContext context = new TreePlacementContext(source.getLevel(), random, this.log, this.leaves);
        context.trunkGrowThrough(this.trunkGrowThrough);
        context.soilProvider(this.soil);
        for (Vector3i sapling : saplings) {
            Block block = source.getLevel().getLoadedBlock(sapling);
            if (block == null || !context.put(sapling, block.getSecondaryState())) {
                return null;
            }
        }

        int treeHeight = this.height.sample(random);
        int foliageHeight = this.foliage.height(random, treeHeight);
        int radius = this.foliage.radius(random);
        Vector3i trunkOrigin = this.roots == null ? origin : this.roots.trunkOrigin(context, origin);
        if (origin.getY() < source.getLevel().getMinHeight() + 1 || Math.max(origin.getY(), trunkOrigin.getY()) + treeHeight + 1 > source.getLevel().getMaxHeight()) {
            return null;
        }

        int freeHeight = this.freeHeight(context, trunkOrigin, treeHeight);
        if (freeHeight < treeHeight && (this.clearance.minimumClippedHeight() < 0 || freeHeight < this.clearance.minimumClippedHeight())) {
            return null;
        }

        if (this.roots != null && !this.roots.place(context, origin, trunkOrigin)) {
            return null;
        }

        List<FoliageAttachment> attachments = this.trunk.place(context, trunkOrigin, Math.min(treeHeight, freeHeight));
        for (FoliageAttachment attachment : attachments) {
            this.foliage.place(context, freeHeight, attachment, foliageHeight, radius);
        }

        for (TreeDecorator decorator : this.decorators) {
            decorator.place(context);
        }

        List<BlockCapture> changes = context.changes();
        return changes == null ? null : new TreeGrowthResult(this.type, changes);
    }

    private int freeHeight(TreePlacementContext context, Vector3i origin, int height) {
        for (int y = 0; y <= height + 1; y++) {
            int radius = this.clearance.radius(height, y);
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    Vector3i position = origin.add(x, y, z);
                    BlockState state = context.read(position);
                    if (state == null || !context.free(position) || !this.ignoreVines && state.getType() == BlockTypes.VINE) {
                        return y - 2;
                    }
                }
            }
        }

        return height;
    }
}
