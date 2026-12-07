package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PistonHeadBlockHandlersTest {

    @Test
    void longArmReachesIntoTheBase() {
        Map<Direction, BoundingBox> expected = Map.of(
                Direction.DOWN, new BoundingBox(0, 0, 0, 1, 1.25f, 1),
                Direction.UP, new BoundingBox(0, -0.25f, 0, 1, 1, 1),
                Direction.NORTH, new BoundingBox(0, 0, 0, 1, 1, 1.25f),
                Direction.SOUTH, new BoundingBox(0, 0, -0.25f, 1, 1, 1),
                Direction.WEST, new BoundingBox(0, 0, 0, 1.25f, 1, 1),
                Direction.EAST, new BoundingBox(-0.25f, 0, 0, 1, 1, 1));
        for (Direction direction : Direction.values()) {
            assertEquals(expected.get(direction), PistonHeadBlockHandlers.shape(direction, false).bounds(), direction.toString());
        }
    }

    @Test
    void shortArmStaysInsideItsBlock() {
        for (Direction direction : Direction.values()) {
            assertEquals(new BoundingBox(0, 0, 0, 1, 1, 1), PistonHeadBlockHandlers.shape(direction, true).bounds(), direction.toString());
        }
    }

    @Test
    void platformIsAQuarterBlockOnThePushingSide() {
        BoundingBox platform = PistonHeadBlockHandlers.shape(Direction.EAST, true).getBoundingBoxes().stream()
                .filter(box -> box.getMinY() == 0)
                .findFirst()
                .orElseThrow();
        assertEquals(new BoundingBox(0.75f, 0, 0, 1, 1, 1), platform);
    }
}
