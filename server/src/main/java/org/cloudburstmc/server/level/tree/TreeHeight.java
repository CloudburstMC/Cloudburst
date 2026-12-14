package org.cloudburstmc.server.level.tree;

import java.util.random.RandomGenerator;

/**
 * Tree height sampled as a base plus two independent random additions.
 *
 * @param base    minimum height, in blocks
 * @param randomA inclusive maximum of the first addition
 * @param randomB inclusive maximum of the second addition
 */
public record TreeHeight(int base, int randomA, int randomB) {

    public TreeHeight {
        if (base < 1 || randomA < 0 || randomB < 0) {
            throw new IllegalArgumentException("Tree height must have a positive base and non-negative variation");
        }
    }

    public int sample(RandomGenerator random) {
        return this.base + random.nextInt(this.randomA + 1) + random.nextInt(this.randomB + 1);
    }
}
