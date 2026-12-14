package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.event.block.BlockFertilizeEvent;
import org.cloudburstmc.api.event.level.StructureGrowEvent;
import org.cloudburstmc.api.level.TreeType;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.item.component.BoneMealItemHandlers;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlockGrowthEventTest {

    private static final Vector3i SOURCE = Vector3i.from(0, 64, 0);
    private static final Vector3i TARGET = SOURCE.add(0, 1, 0);

    @Test
    void naturalGrowthFiresOnlyStructureGrowthAndHonorsCancellation() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> {
            assertFalse(event.isFromBonemeal());
            assertNull(event.getPlayer());
            event.cancellation().cancel();
        });

        assertFalse(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        assertEquals(1, world.getEvents(StructureGrowEvent.class).size());
        assertTrue(world.getEvents(BlockFertilizeEvent.class).isEmpty());
        assertSame(BlockStates.OAK_SAPLING, world.state(SOURCE));
        assertSame(BlockStates.AIR, world.state(TARGET));
    }

    @Test
    void fertilizationReceivesStructureCancellationAfterStructureListeners() {
        BlockTestWorld world = world();
        List<Class<?>> order = new ArrayList<>();
        world.onEvent(Event.class, event -> {
            order.add(event.getClass());
            if (event instanceof StructureGrowEvent growth) {
                assertTrue(growth.isFromBonemeal());
                growth.cancellation().cancel();
            } else if (event instanceof BlockFertilizeEvent fertilize) {
                assertTrue(fertilize.cancellation().isCancelled());
            }
        });

        assertFalse(fertilize(world));
        assertEquals(List.of(StructureGrowEvent.class, BlockFertilizeEvent.class), order);
        assertSame(BlockStates.OAK_SAPLING, world.state(SOURCE));
        assertSame(BlockStates.AIR, world.state(TARGET));
    }

    @Test
    void fertilizationCanOverrideCancellationAndReceivesEditedCaptures() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> {
            event.cancellation().cancel();
            event.getBlocks().getFirst().setState(BlockStates.DIAMOND_BLOCK);
        });
        world.onEvent(BlockFertilizeEvent.class, event -> {
            assertTrue(event.cancellation().isCancelled());
            assertSame(BlockStates.DIAMOND_BLOCK, event.getBlocks().getFirst().getState());
            event.cancellation().allow();
        });

        assertTrue(fertilize(world));
        assertSame(BlockStates.DIAMOND_BLOCK, world.state(SOURCE));
        assertSame(BlockStates.OAK_LEAVES, world.state(TARGET));
    }

    @Test
    void listenersCanReplaceTheEntireProposal() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> {
            event.getBlocks().clear();
            event.getBlocks().add(new BlockCapture(world.block(SOURCE), BlockStates.DIAMOND_BLOCK));
        });

        assertTrue(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        assertSame(BlockStates.DIAMOND_BLOCK, world.state(SOURCE));
        assertSame(BlockStates.AIR, world.state(TARGET));
    }

    @Test
    void editingAndCancellingACaptureLeavesTheLevelUnchanged() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> {
            event.getBlocks().getFirst().setState(BlockStates.DIAMOND_BLOCK);
            event.cancellation().cancel();
        });

        assertFalse(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        assertSame(BlockStates.OAK_SAPLING, world.state(SOURCE));
        assertSame(BlockStates.AIR, world.state(TARGET));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void staleCapturesCannotOverwriteListenerChanges(boolean changeSource) {
        BlockTestWorld world = world();
        Vector3i changed = changeSource ? SOURCE : TARGET;
        world.onEvent(BlockFertilizeEvent.class, event -> world.setState(changed, BlockStates.STONE));

        assertFalse(fertilize(world));
        assertSame(BlockStates.STONE, world.state(changed));
        assertSame(changeSource ? BlockStates.AIR : BlockStates.OAK_SAPLING, world.state(changeSource ? TARGET : SOURCE));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void invalidCapturesRejectTheWholeProposal(boolean foreignLevel) {
        BlockTestWorld world = world();
        BlockTestWorld other = world();
        Vector3i outside = Vector3i.from(0, 320, 0);
        Block invalid = foreignLevel ? other.block(TARGET) : world.block(outside);
        world.onEvent(StructureGrowEvent.class, event -> event.getBlocks().add(new BlockCapture(invalid, BlockStates.STONE)));

        assertFalse(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        assertSame(BlockStates.OAK_SAPLING, world.state(SOURCE));
        assertSame(BlockStates.AIR, world.state(TARGET));
        assertSame(BlockStates.AIR, world.state(outside));
        assertSame(BlockStates.AIR, other.state(TARGET));
    }

    private static boolean fertilize(BlockTestWorld world) {
        TreeGrowthResult tree = proposal(world);
        FertilizationResult result = new FertilizationResult(tree.changes(), List.of(), true, tree.type());
        return BoneMealItemHandlers.applyFertilization(world.block(SOURCE), null, result);
    }

    private static TreeGrowthResult proposal(BlockTestWorld world) {
        return new TreeGrowthResult(TreeType.TREE, List.of(
                new BlockCapture(world.block(SOURCE), BlockStates.OAK_LOG),
                new BlockCapture(world.block(TARGET), BlockStates.OAK_LEAVES)));
    }

    private static BlockTestWorld world() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(SOURCE, BlockStates.OAK_SAPLING);
        return world;
    }
}
