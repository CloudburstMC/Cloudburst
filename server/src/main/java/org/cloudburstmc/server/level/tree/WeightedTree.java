package org.cloudburstmc.server.level.tree;

import java.util.Objects;

public record WeightedTree(TreeConfiguration configuration, int weight) {

    public WeightedTree {
        Objects.requireNonNull(configuration, "configuration");
        if (weight < 1) {
            throw new IllegalArgumentException("Tree weight must be positive");
        }
    }
}
