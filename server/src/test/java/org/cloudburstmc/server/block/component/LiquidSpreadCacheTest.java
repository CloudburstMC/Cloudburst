package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LiquidSpreadCacheTest {

    @Test
    void missingBlocksAreCachedAndFullHeightCoordinatesRemainDistinct() {
        LiquidBlockHandlers.SpreadCache cache = new LiquidBlockHandlers.SpreadCache();
        Vector3i first = Vector3i.from(-17, -64, 4);
        Vector3i formerlyAliased = Vector3i.from(-17, 448, 4);
        AtomicInteger lookups = new AtomicInteger();
        assertNull(cache.block(first, position -> {
            lookups.incrementAndGet();
            return null;
        }));
        assertNull(cache.block(Vector3i.from(-17, -64, 4), position -> {
            fail("A missing loaded block must also be cached");
            return null;
        }));
        Block marker = block();
        assertSame(marker, cache.block(formerlyAliased, position -> {
            lookups.incrementAndGet();
            return marker;
        }));
        assertSame(marker, cache.block(formerlyAliased, position -> {
            fail("Successful lookups must be reused");
            return null;
        }));
        assertEquals(2, lookups.get());
    }

    @Test
    void horizontalCoordinatesAreNotTruncatedToPackedBitWidths() {
        LiquidBlockHandlers.SpreadCache cache = new LiquidBlockHandlers.SpreadCache();
        Vector3i origin = Vector3i.ZERO;
        Vector3i distant = Vector3i.from(1 << 26, 0, 0);
        Block first = block();
        Block second = block();
        assertSame(first, cache.block(origin, position -> first));
        assertSame(second, cache.block(distant, position -> second));
    }

    @Test
    void flowCacheSeparatesDirectionsAndStoresBothPositiveAndNegativeResults() {
        LiquidBlockHandlers.SpreadCache cache = new LiquidBlockHandlers.SpreadCache();
        Vector3i position = Vector3i.from(-2, -32, -1);
        assertFalse(cache.flow(Direction.NORTH, position, () -> false));
        assertFalse(cache.flow(Direction.NORTH, position, () -> {
            fail("A rejected flow is a cached result");
            return true;
        }));
        assertTrue(cache.flow(Direction.SOUTH, position, () -> true));
        assertTrue(cache.flow(Direction.SOUTH, position, () -> {
            fail("An accepted flow is a cached result");
            return false;
        }));
        assertTrue(cache.flow(Direction.NORTH, position.add(0, 512, 0), () -> true));
    }

    private static Block block() {
        return (Block) Proxy.newProxyInstance(Block.class.getClassLoader(), new Class<?>[]{Block.class},
                (proxy, method, args) -> { throw new AssertionError("Unexpected block access: " + method); });
    }
}
