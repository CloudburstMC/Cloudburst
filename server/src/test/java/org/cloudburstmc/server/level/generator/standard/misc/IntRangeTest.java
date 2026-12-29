package org.cloudburstmc.server.level.generator.standard.misc;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntRangeTest {

    @Test
    void gaussianLapisHeightsStayInTheConfiguredRange() {
        IntRange heights = new IntRange(0, 32, true, false);
        Random random = new Random(0);

        for (int i = 0; i < 100; i++) {
            int height = heights.rand(random);
            assertTrue(heights.contains(height), "Unexpected lapis height " + height);
        }
    }

    @Test
    void gaussianSingletonAlwaysReturnsItsOnlyValue() {
        IntRange range = new IntRange(64, 64, true, false);
        Random random = new Random(0);

        for (int i = 0; i < 100; i++) {
            assertEquals(64, range.rand(random));
        }
    }
}
