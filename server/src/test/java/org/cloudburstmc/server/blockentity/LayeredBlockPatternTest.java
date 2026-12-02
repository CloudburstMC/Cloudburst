package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.math.vector.Vector3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LayeredBlockPatternTest {

    private static final LayeredBlockPattern PYRAMID = LayeredBlockPattern.solidSquares(3, 5, 7, 9);
    private static final Vector3i ORIGIN = Vector3i.from(-18, -55, 31);

    @Test
    void everyPyramidCellIsRequiredAndOnlyContiguousLayersCount() {
        Set<Vector3i> complete = new HashSet<>();
        assertEquals(4, PYRAMID.completedLayers(ORIGIN, -64, position -> {
            complete.add(position);
            return true;
        }));
        assertEquals(164, complete.size());
        for (Vector3i missing : complete) {
            int depth = ORIGIN.getY() - missing.getY();
            assertEquals(depth - 1,
                    PYRAMID.completedLayers(ORIGIN, -64, position -> !position.equals(missing)), missing.toString());
        }
    }

    @Test
    void worldFloorStopsQueriesBeforeAnUnavailableLayer() {
        List<Vector3i> reads = new ArrayList<>();
        assertEquals(2, PYRAMID.completedLayers(ORIGIN, ORIGIN.getY() - 2, position -> {
            reads.add(position);
            return true;
        }));
        assertEquals(34, reads.size());
        assertTrue(reads.stream().allMatch(position -> position.getY() >= ORIGIN.getY() - 2));
        assertEquals(0, PYRAMID.completedLayers(ORIGIN, ORIGIN.getY(), position -> {
            fail("No block below the world floor may be queried");
            return true;
        }));
    }

    @Test
    void usesCompiledGeometryAndStopsAtTheFirstMissingOrUnloadedCell() {
        int[] widths = {1, 3};
        LayeredBlockPattern pattern = LayeredBlockPattern.solidSquares(widths);
        widths[0] = 9;
        List<Vector3i> reads = new ArrayList<>();
        assertEquals(1, pattern.completedLayers(ORIGIN, -64, position -> {
            reads.add(position);
            return reads.size() == 1;
        }));
        assertEquals(List.of(ORIGIN.add(0, -1, 0), ORIGIN.add(-1, -2, -1)), reads);
        assertThrows(IllegalArgumentException.class, () -> LayeredBlockPattern.solidSquares(2));
    }
}
