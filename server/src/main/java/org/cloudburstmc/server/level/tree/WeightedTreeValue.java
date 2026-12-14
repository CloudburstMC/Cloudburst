package org.cloudburstmc.server.level.tree;

public record WeightedTreeValue(int value, int weight) {

    public WeightedTreeValue {
        if (weight < 1) {
            throw new IllegalArgumentException("Tree value weight must be positive");
        }
    }
}
