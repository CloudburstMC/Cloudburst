package org.cloudburstmc.server.block.util;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.registry.VanillaBlockBehaviors;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PistonStructureResolverTest {

    private static final Vector3i PISTON = Vector3i.from(0, 64, 0);

    @Test
    void slimePulledInFromTheSideBringsItsOwnSideNeighbors() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i slime = Vector3i.from(1, 64, 0);
        Vector3i stone = Vector3i.from(1, 65, 0);
        Vector3i sideSlime = Vector3i.from(1, 64, 1);
        Vector3i sideStone = Vector3i.from(1, 65, 1);
        world.setState(slime, BlockTypes.SLIME.getDefaultState());
        world.setState(stone, BlockTypes.STONE.getDefaultState());
        world.setState(sideSlime, BlockTypes.SLIME.getDefaultState());
        world.setState(sideStone, BlockTypes.STONE.getDefaultState());

        PistonStructureResolver resolver = new PistonStructureResolver(VanillaBlockBehaviors.PISTONS, world.block(PISTON).getLevel(), PISTON,
                Direction.EAST, true);

        assertTrue(resolver.resolve());
        assertEquals(List.of(slime, stone, sideSlime, sideStone), resolver.getToPush());
        assertEquals(List.of(), resolver.getToDestroy());
    }

    @Test
    void retractionPlansAroundTheHeadWithoutRemovingIt() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i head = Direction.EAST.relative(PISTON);
        Vector3i pulled = Direction.EAST.relative(PISTON, 2);
        BlockState headState = BlockTypes.STICKY_PISTON_ARM_COLLISION.getDefaultState();
        world.setState(head, headState);
        world.setState(pulled, BlockTypes.STONE.getDefaultState());

        PistonStructureResolver resolver = new PistonStructureResolver(
                VanillaBlockBehaviors.PISTONS, world.block(PISTON).getLevel(), PISTON, Direction.EAST, false);

        assertTrue(resolver.resolve());
        assertEquals(List.of(pulled), resolver.getToPush());
        assertEquals(headState, world.block(head).getState());
    }
}
