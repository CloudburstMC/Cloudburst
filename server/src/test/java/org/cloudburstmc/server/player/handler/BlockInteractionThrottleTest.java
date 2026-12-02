package org.cloudburstmc.server.player.handler;

import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockInteractionThrottleTest {

    private static final Vector3i POSITION = Vector3i.from(10, 70, -5);

    @Test
    void heldUseIsAllowedAtTheBoundaryEvenAfterRepeatedRejections() {
        BlockInteractionThrottle throttle = new BlockInteractionThrottle();
        assertTrue(use(throttle, 0));
        assertFalse(use(throttle, 1));
        assertFalse(use(throttle, 50));
        assertFalse(use(throttle, 109));
        assertTrue(use(throttle, 110));
        assertFalse(use(throttle, 111));
        assertTrue(use(throttle, 220));
    }

    @Test
    void changingBlockOrFaceDoesNotDelayAValidInteraction() {
        BlockInteractionThrottle throttle = new BlockInteractionThrottle();
        assertTrue(use(throttle, 0));
        assertTrue(throttle.tryAcquire(POSITION, Direction.NORTH, 1));
        assertFalse(throttle.tryAcquire(POSITION, Direction.NORTH, 2));
        assertTrue(throttle.tryAcquire(POSITION.add(1, 0, 0), Direction.NORTH, 3));
        assertTrue(throttle.tryAcquire(POSITION, Direction.NORTH, 4));
    }

    @Test
    void respawnResetAllowsTheFirstInteractionImmediately() {
        BlockInteractionThrottle throttle = new BlockInteractionThrottle();
        assertTrue(use(throttle, 0));
        assertFalse(use(throttle, 1));
        throttle.reset();
        assertTrue(use(throttle, 1));
    }

    @Test
    void arbitraryMonotonicOriginAndLongWraparoundAreSupported() {
        BlockInteractionThrottle throttle = new BlockInteractionThrottle();
        long origin = Long.MAX_VALUE - TimeUnit.MILLISECONDS.toNanos(50);
        assertTrue(throttle.tryAcquire(POSITION, Direction.UP, origin));
        assertFalse(throttle.tryAcquire(POSITION, Direction.UP, origin + TimeUnit.MILLISECONDS.toNanos(109)));
        assertTrue(throttle.tryAcquire(POSITION, Direction.UP, origin + TimeUnit.MILLISECONDS.toNanos(110)));
    }

    private static boolean use(BlockInteractionThrottle throttle, long milliseconds) {
        return throttle.tryAcquire(POSITION, Direction.UP, TimeUnit.MILLISECONDS.toNanos(milliseconds));
    }
}
