package org.cloudburstmc.server.level.tree;

import java.util.random.RandomGenerator;

public record ConstantTreeInt(int value) implements TreeIntProvider {

    @Override
    public int sample(RandomGenerator random) {
        return this.value;
    }
}
