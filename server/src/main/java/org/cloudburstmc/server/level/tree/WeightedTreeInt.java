package org.cloudburstmc.server.level.tree;

import java.util.List;
import java.util.random.RandomGenerator;

public class WeightedTreeInt implements TreeIntProvider {

    private final List<WeightedTreeValue> values;
    private final int totalWeight;

    public WeightedTreeInt(List<WeightedTreeValue> values) {
        this.values = List.copyOf(values);
        this.totalWeight = this.values.stream().mapToInt(WeightedTreeValue::weight).reduce(0, Math::addExact);
        if (this.totalWeight == 0) {
            throw new IllegalArgumentException("A weighted tree value requires at least one entry");
        }
    }

    @Override
    public int sample(RandomGenerator random) {
        int selected = random.nextInt(this.totalWeight);
        for (WeightedTreeValue entry : this.values) {
            selected -= entry.weight();
            if (selected < 0) {
                return entry.value();
            }
        }

        throw new IllegalStateException("Tree value weights did not cover the selection");
    }
}
