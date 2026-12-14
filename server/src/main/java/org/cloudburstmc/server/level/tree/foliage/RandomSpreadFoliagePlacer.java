package org.cloudburstmc.server.level.tree.foliage;

import org.cloudburstmc.server.level.tree.FoliageAttachment;
import org.cloudburstmc.server.level.tree.TreeIntProvider;
import org.cloudburstmc.server.level.tree.TreePlacementContext;

import java.util.random.RandomGenerator;

public class RandomSpreadFoliagePlacer extends TreeFoliagePlacer {

    private final TreeIntProvider height;
    private final int attempts;

    public RandomSpreadFoliagePlacer(TreeIntProvider radius, TreeIntProvider offset, TreeIntProvider height, int attempts) {
        super(radius, offset);
        this.height = height;
        this.attempts = attempts;
    }

    @Override
    public int height(RandomGenerator random, int treeHeight) {
        return this.height.sample(random);
    }

    @Override
    protected void place(TreePlacementContext context, int treeHeight, FoliageAttachment attachment, int height, int radius, int offset) {
        RandomGenerator random = context.random();
        for (int i = 0; i < this.attempts; i++) {
            context.placeLeaf(attachment.position().add(
                    random.nextInt(radius) - random.nextInt(radius),
                    random.nextInt(height) - random.nextInt(height),
                    random.nextInt(radius) - random.nextInt(radius))
            );
        }
    }
}
