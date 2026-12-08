package org.cloudburstmc.server.player.handler;

import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockInteractionThrottleTest {

    private static final Vector3i POSITION = Vector3i.from(10, 70, -5);
    private static final Vector3f PLAYER_POSITION = Vector3f.from(10.5f, 71, -4.5f);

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
        assertTrue(throttle.tryBegin(POSITION, Direction.NORTH, PLAYER_POSITION, 1));
        assertFalse(throttle.tryBegin(POSITION, Direction.NORTH, PLAYER_POSITION, 2));
        assertTrue(throttle.tryBegin(POSITION.add(1, 0, 0), Direction.NORTH, PLAYER_POSITION, 3));
        assertTrue(throttle.tryBegin(POSITION, Direction.NORTH, PLAYER_POSITION, 4));
    }

    @Test
    void jumpCanRetryAfterClearingThePlacementSpace() {
        BlockInteractionThrottle throttle = new BlockInteractionThrottle();
        assertTrue(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION.add(0, 0.75f, 0), nanoseconds(0)));
        assertFalse(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION.add(0, 0.75f, 0), nanoseconds(1)));
        assertTrue(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION.add(0, 1.001f, 0), nanoseconds(52)));
        throttle.markHandled();

        assertFalse(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION.add(0, 1.16f, 0), nanoseconds(102)));
        assertTrue(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION.add(0, 1.21f, 0), nanoseconds(162)));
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
        assertTrue(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION, origin));
        assertFalse(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION, origin + nanoseconds(109)));
        assertTrue(throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION, origin + nanoseconds(110)));
    }

    private static boolean use(BlockInteractionThrottle throttle, long milliseconds) {
        return throttle.tryBegin(POSITION, Direction.UP, PLAYER_POSITION, nanoseconds(milliseconds));
    }

    private static long nanoseconds(long milliseconds) {
        return TimeUnit.MILLISECONDS.toNanos(milliseconds);
    }
}
