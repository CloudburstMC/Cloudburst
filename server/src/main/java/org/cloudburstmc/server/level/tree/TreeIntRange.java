package org.cloudburstmc.server.level.tree;

import java.util.random.RandomGenerator;

public record TreeIntRange(int minimum, int maximum) implements TreeIntProvider {

    public TreeIntRange {
        if (minimum > maximum) {
            throw new IllegalArgumentException("Invalid tree value range");
        }
    }

    @Override
    public int sample(RandomGenerator random) {
        return this.minimum + random.nextInt(this.maximum - this.minimum + 1);
    }
}
