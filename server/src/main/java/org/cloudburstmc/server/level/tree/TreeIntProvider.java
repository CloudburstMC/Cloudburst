package org.cloudburstmc.server.level.tree;

import java.util.random.RandomGenerator;

@FunctionalInterface
public interface TreeIntProvider {

    int sample(RandomGenerator random);
}
