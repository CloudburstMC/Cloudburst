package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockCapture;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.TreeGrowthResult;
import org.cloudburstmc.api.blockentity.Beehive;
import org.cloudburstmc.api.blockentity.BeehiveState;
import org.cloudburstmc.api.event.level.StructureGrowEvent;
import org.cloudburstmc.api.level.TreeType;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockGrowth;
import org.cloudburstmc.server.blockentity.BeehiveBlockEntity;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TreeBlockEntityGrowthTest {

    private static final Vector3i SOURCE = Vector3i.from(0, 64, 0);
    private static final Vector3i NEST = SOURCE.add(1, 2, 0);

    @Test
    void storedEntitiesAreAppliedOnlyAfterGrowthIsAccepted() {
        BlockTestWorld world = world();
        TreeGrowthResult proposal = proposal(world);
        assertNull(world.block(NEST).getLevel().getBlockEntity(NEST));
        assertTrue(BlockGrowth.growTree(world.block(SOURCE), proposal));
        Beehive hive = assertInstanceOf(Beehive.class, world.block(NEST).getLevel().getBlockEntity(NEST));
        assertTrue(hive.getEntityCount() >= 2 && hive.getEntityCount() <= 3);
    }

    @Test
    void cancellationDoesNotCreateBlockEntities() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> event.cancellation().cancel());
        assertFalse(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        assertSame(BlockStates.AIR, world.state(NEST));
        assertNull(world.block(NEST).getLevel().getBlockEntity(NEST));
    }

    @Test
    void replacingAProposalWithoutItsContentsCreatesAnEmptyNest() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> event.getBlocks().replaceAll(change ->
                new BlockCapture(change.getBlock(), change.getState())));
        assertTrue(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        Beehive hive = assertInstanceOf(Beehive.class, world.block(NEST).getLevel().getBlockEntity(NEST));
        assertEquals(0, hive.getEntityCount());
    }

    @Test
    void listenersCanEditCapturedOccupantsBeforeTheNestExists() {
        BlockTestWorld world = world();
        world.onEvent(StructureGrowEvent.class, event -> {
            BlockCapture nest = event.getBlocks().stream()
                    .filter(block -> block.getState().getType() == BlockTypes.BEE_NEST).findFirst().orElseThrow();
            BeehiveState contents = assertInstanceOf(BeehiveState.class, nest.getBlockEntityState());
            contents.clearEntities();
            contents.setMaxEntities(7);
            contents.setFlower(NEST.add(2, 0, 0));
            assertNull(world.block(NEST).getLevel().getBlockEntity(NEST));
        });

        assertTrue(BlockGrowth.growTree(world.block(SOURCE), proposal(world)));
        Beehive hive = assertInstanceOf(Beehive.class, world.block(NEST).getLevel().getBlockEntity(NEST));
        assertEquals(0, hive.getEntityCount());
        assertEquals(7, hive.getMaxEntities());
        assertEquals(NEST.add(2, 0, 0), hive.getFlower());
    }

    private static TreeGrowthResult proposal(BlockTestWorld world) {
        return new TreeGrowthResult(TreeType.TREE, List.of(
                new BlockCapture(world.block(SOURCE), BlockStates.OAK_LOG),
                new BlockCapture(world.block(NEST), BlockStates.BEE_NEST, BeehiveBlockEntity.generatedSnapshot(new Random(0)))
        ));
    }

    private static BlockTestWorld world() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(SOURCE, BlockStates.OAK_SAPLING);
        return world;
    }
}
