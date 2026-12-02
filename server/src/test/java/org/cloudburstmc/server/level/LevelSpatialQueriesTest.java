package org.cloudburstmc.server.level;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LevelSpatialQueriesTest {

    @Test
    void columnCoordinatesRoundTripAcrossNegativeChunkEdges() {
        int[] coordinates = {Integer.MIN_VALUE, -33, -32, -17, -16, -1, 0, 15, 16, Integer.MAX_VALUE};
        for (int x : coordinates) {
            for (int z : coordinates) {
                LevelSpatialQueries.Column column = LevelSpatialQueries.Column.at(x, z);
                assertEquals(x, (long) column.chunkX() * 16 + column.localX());
                assertEquals(z, (long) column.chunkZ() * 16 + column.localZ());
                assertTrue(column.localX() >= 0 && column.localX() < 16);
                assertTrue(column.localZ() >= 0 && column.localZ() < 16);
            }
        }
    }

    @Test
    void mapSamplingStopsAtFirstNontransparentColorAndExcludesBottomTwoLayers() {
        List<Integer> visited = new ArrayList<>();
        Color translucent = new Color(40, 50, 60, 1);
        assertSame(translucent, LevelSpatialQueries.mapColor(5, height -> {
            visited.add(height);
            return height == 3 ? translucent : new Color(0, true);
        }));
        assertEquals(List.of(5, 4, 3), visited);
        visited.clear();
        assertEquals(Color.BLACK, LevelSpatialQueries.mapColor(3, height -> {
            visited.add(height);
            return new Color(0, true);
        }));
        assertEquals(List.of(3, 2), visited);
        assertEquals(Color.BLACK, LevelSpatialQueries.mapColor(1, height -> {
            fail("Bottom layers must not be sampled");
            return Color.RED;
        }));
    }

    @Test
    void neighborChecksUseOnlyCardinalCoordinatesWithoutLoadingChunks() {
        for (int z : new int[] {-1, 0, 1}) {
            Set<Long> expected = Set.of(CloudChunk.key(-2, z + 1), CloudChunk.key(-2, z - 1),
                    CloudChunk.key(-1, z), CloudChunk.key(-3, z));
            Set<Long> queried = new HashSet<>();
            assertTrue(LevelSpatialQueries.cardinalChunksLoaded(-2, z, key -> {
                queried.add(key);
                return expected.contains(key);
            }));
            assertEquals(expected, queried);
            for (long missing : expected) {
                assertFalse(LevelSpatialQueries.cardinalChunksLoaded(-2, z, key -> key != missing));
            }
        }
    }

    @Test
    void blockChangeWakesExactlyTheSpatialQueryResults() {
        Entity first = entity();
        Entity second = entity();
        List<Entity> scheduled = new ArrayList<>();
        LevelSpatialQueries.wakeEntities(Vector3i.from(-16, 40, 0), bounds -> {
            assertEquals(new BoundingBox(-17, 39, -1, -15, 41, 1), bounds);
            return List.of(first, second);
        }, scheduled::add);
        assertEquals(2, scheduled.size());
        assertSame(first, scheduled.get(0));
        assertSame(second, scheduled.get(1));
    }

    private static Entity entity() {
        return (Entity) Proxy.newProxyInstance(Entity.class.getClassLoader(), new Class<?>[]{Entity.class},
                (proxy, method, args) -> { throw new AssertionError("Unexpected entity access: " + method); });
    }
}
