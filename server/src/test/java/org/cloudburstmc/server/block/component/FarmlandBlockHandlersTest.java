package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.event.block.BlockFadeEvent;
import org.cloudburstmc.api.event.block.MoistureChangeEvent;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FarmlandBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);
    private static final Vector3i ABOVE = POSITION.add(0, 1, 0);

    private BlockTestWorld world;

    @BeforeEach
    void setUp() {
        this.world = new BlockTestWorld(BlockTestRegistry.get());
        this.world.setState(POSITION, farmland(0));
    }

    @Test
    void waterWithinFourBlocksHydrates() {
        this.world.setState(ABOVE, BlockTypes.WHEAT.getDefaultState());
        this.world.setState(POSITION.add(5, 0, 0), BlockStates.WATER);
        this.randomTick();

        assertSame(farmland(0), this.world.state(POSITION));

        this.world.setState(POSITION.add(4, 0, 4), BlockStates.WATER);
        this.randomTick();

        assertSame(farmland(7), this.world.state(POSITION));
        assertEquals(1, this.world.getEvents(MoistureChangeEvent.class).size());
    }

    @Test
    void rainHydrates() {
        this.world.setRaining(true);

        this.randomTick();

        assertSame(farmland(7), this.world.state(POSITION));
    }

    @Test
    void driesOneLevelAtATimeUnlessCanceled() {
        this.world.setState(POSITION, farmland(7));
        this.randomTick();

        assertSame(farmland(6), this.world.state(POSITION));

        this.world.onEvent(MoistureChangeEvent.class, event -> event.cancellation().cancel());
        this.randomTick();

        assertSame(farmland(6), this.world.state(POSITION));
    }

    @Test
    void dryFarmlandTurnsToDirtOnlyWithoutACrop() {
        this.world.setState(ABOVE, BlockTypes.WHEAT.getDefaultState());
        this.randomTick();

        assertSame(farmland(0), this.world.state(POSITION));

        this.world.setState(ABOVE, BlockStates.AIR);
        this.randomTick();

        assertSame(BlockStates.DIRT, this.world.state(POSITION));
        assertEquals(1, this.world.getEvents(BlockFadeEvent.class).size());
    }

    @Test
    void solidBlockAboveSchedulesTheChangeToDirt() {
        this.world.setState(ABOVE, BlockStates.STONE);
        Block block = this.world.block(POSITION);

        block.requireComponent(BlockComponents.ON_NEIGHBOUR_CHANGED).execute(block, BlockTypes.AIR, false);

        assertEquals(List.of(1), this.world.getScheduledDelays());
        assertSame(farmland(0), this.world.state(POSITION));

        block.requireComponent(BlockComponents.ON_TICK).execute(block, null);

        assertSame(BlockStates.DIRT, this.world.state(POSITION));
    }

    @Test
    void fenceGateAboveKeepsFarmland() {
        this.world.setState(ABOVE, BlockTypes.OAK_FENCE_GATE.getDefaultState());
        Block block = this.world.block(POSITION);

        block.requireComponent(BlockComponents.ON_NEIGHBOUR_CHANGED).execute(block, BlockTypes.AIR, false);
        this.randomTick();

        assertTrue(this.world.getScheduledDelays().isEmpty());
        assertSame(farmland(0), this.world.state(POSITION));
    }

    private void randomTick() {
        Block block = this.world.block(POSITION);
        block.requireComponent(BlockComponents.ON_RANDOM_TICK).execute(block, null);
    }

    private static BlockState farmland(int moisture) {
        return BlockTypes.FARMLAND.getDefaultState().withTrait(BlockTraits.MOISTURIZED_AMOUNT, moisture);
    }
}
