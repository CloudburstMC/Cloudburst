package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.event.block.BlockFormEvent;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LiquidReactionTest {

    private static final Vector3i POSITION = Vector3i.from(4, 64, 4);

    @Test
    void sourceAndFlowingWaterFreezeBesideBlueIceInEveryHorizontalDirection() {
        for (BlockState water : new BlockState[]{BlockStates.WATER, BlockStates.FLOWING_WATER}) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockTestWorld world = world(water);
                world.setState(direction.relative(POSITION), BlockStates.BLUE_ICE);

                assertTrue(LiquidBlockHandlers.react(world.block(POSITION)));
                assertSame(BlockStates.BRITTLE_ICE, world.state(POSITION));
                assertTrue(world.getSounds().isEmpty());
            }
        }
    }

    @Test
    void blueIceAboveOrBelowWaterDoesNotFreezeIt() {
        for (Direction direction : new Direction[]{Direction.UP, Direction.DOWN}) {
            BlockTestWorld world = world(BlockStates.WATER);
            world.setState(direction.relative(POSITION), BlockStates.BLUE_ICE);

            assertFalse(LiquidBlockHandlers.react(world.block(POSITION)));
            assertSame(BlockStates.WATER, world.state(POSITION));
        }
    }

    @Test
    void packedIceDoesNotFreezeAdjacentWater() {
        BlockTestWorld world = world(BlockStates.WATER);
        world.setState(POSITION.add(1, 0, 0), BlockStates.PACKED_ICE);

        assertFalse(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.WATER, world.state(POSITION));
    }

    @Test
    void blueIceDoesNotReplaceWaterloggedContainers() {
        BlockTestWorld world = world(BlockStates.OAK_SLAB);
        world.setLiquid(POSITION, BlockStates.WATER.getLiquidState());
        world.setState(POSITION.add(1, 0, 0), BlockStates.BLUE_ICE);

        assertFalse(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.OAK_SLAB, world.state(POSITION));
        assertFalse(world.block(POSITION).getLiquid().isEmpty());
    }

    @Test
    void cancellingFormationPreservesTheWater() {
        BlockTestWorld world = world(BlockStates.WATER);
        world.setState(POSITION.add(1, 0, 0), BlockStates.BLUE_ICE);
        world.onEvent(BlockFormEvent.class, event -> event.cancellation().cancel());

        assertFalse(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.WATER, world.state(POSITION));
    }

    @Test
    void formationUsesTheReplacementChosenByTheEvent() {
        BlockTestWorld world = world(BlockStates.WATER);
        world.setState(POSITION.add(1, 0, 0), BlockStates.BLUE_ICE);
        world.onEvent(BlockFormEvent.class, event -> event.setNewState(BlockStates.PACKED_ICE));

        assertTrue(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.PACKED_ICE, world.state(POSITION));
    }

    @Test
    void formationDoesNotOverwriteABlockChangedByAnEventListener() {
        BlockTestWorld world = world(BlockStates.WATER);
        world.setState(POSITION.add(1, 0, 0), BlockStates.BLUE_ICE);
        world.onEvent(BlockFormEvent.class, event -> world.setState(POSITION, BlockStates.STONE));

        assertFalse(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.STONE, world.state(POSITION));
    }

    @Test
    void unloadedNeighborsDoNotCauseFormation() {
        BlockTestWorld world = world(BlockStates.WATER);
        Vector3i neighbor = POSITION.add(1, 0, 0);
        world.setState(neighbor, BlockStates.BLUE_ICE);
        world.unload(neighbor);

        assertFalse(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.WATER, world.state(POSITION));
    }

    @Test
    void sourceLavaStillFormsObsidianBesideWater() {
        BlockTestWorld world = world(BlockStates.LAVA);
        world.setState(POSITION.add(1, 0, 0), BlockStates.WATER);

        assertTrue(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.OBSIDIAN, world.state(POSITION));
    }

    @Test
    void flowingLavaStillFormsCobblestoneBesideWater() {
        BlockTestWorld world = world(BlockStates.FLOWING_LAVA.withTrait(BlockTraits.LIQUID_DEPTH, 1));
        world.setState(POSITION.add(1, 0, 0), BlockStates.WATER);

        assertTrue(LiquidBlockHandlers.react(world.block(POSITION)));
        assertSame(BlockStates.COBBLESTONE, world.state(POSITION));
    }

    private static BlockTestWorld world(BlockState state) {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(POSITION, state);
        return world;
    }
}
