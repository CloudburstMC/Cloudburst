package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class RedShrubBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);

    @Test
    void boneMealSpreadsToOneEmptySupportedNeighbor() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i east = POSITION.add(1, 0, 0);
        world.setState(POSITION, BlockTypes.RED_SHRUB.getDefaultState());
        world.setState(east.sub(0, 1, 0), BlockStates.GRASS_BLOCK);
        Block shrub = world.block(POSITION);

        FertilizationResult result = shrub.requireComponent(BlockComponents.FERTILIZE)
                .execute(shrub, null, new Random(0));

        assertEquals(1, result.changes().size());
        assertEquals(east, result.changes().getFirst().getBlock().getPosition());
        assertSame(BlockTypes.RED_SHRUB.getDefaultState(), result.changes().getFirst().getState());
        assertTrue(result.drops().isEmpty());
    }

    @Test
    void boneMealDoesNotReplaceAnOccupiedNeighbor() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i east = POSITION.add(1, 0, 0);
        world.setState(POSITION, BlockTypes.RED_SHRUB.getDefaultState());
        world.setState(east.sub(0, 1, 0), BlockStates.GRASS_BLOCK);
        world.setState(east, BlockStates.SHORT_GRASS);
        Block shrub = world.block(POSITION);

        assertFalse(shrub.requireComponent(BlockComponents.FERTILIZE)
                .execute(shrub, null, new Random(0)).succeeded());
    }
}
