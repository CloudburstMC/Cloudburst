package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.BedProperties;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BedPropertiesTest {

    private static final Vector3i FOOT = Vector3i.from(0, 64, 0);
    private static final Vector3i HEAD = Direction.SOUTH.relative(FOOT);

    @Test
    void strawBedsDoNotChangeRespawnOrExplodeAndAreConsumedOnLeave() {
        BedProperties straw = BlockTestRegistry.get().requireComponent(BlockTypes.STRAW_BED, BlockComponents.BED_PROPERTIES);

        assertFalse(straw.setsRespawn());
        assertFalse(straw.explodesWhenUnavailable());
        assertTrue(straw.consumedOnLeave());

        assertEquals(new BedProperties(true, false, true, null),
                BlockTestRegistry.get().requireComponent(BlockTypes.BED, BlockComponents.BED_PROPERTIES));
    }

    @Test
    void consumingEitherHalfRemovesBothWithoutItemDrops() {
        for (Vector3i used : List.of(FOOT, HEAD)) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            BlockState base = BlockTypes.STRAW_BED.getDefaultState()
                    .withTrait(BlockTraits.CARDINAL_DIRECTION, CardinalDirection.SOUTH);
            world.setState(FOOT, base.withTrait(BlockTraits.IS_HEAD_PIECE, false));
            world.setState(HEAD, base.withTrait(BlockTraits.IS_HEAD_PIECE, true));

            BedBlockHandlers.consume(world.block(used));

            assertSame(BlockStates.AIR, world.state(FOOT));
            assertSame(BlockStates.AIR, world.state(HEAD));
            assertTrue(world.getDrops().isEmpty());
        }
    }

    @Test
    void consumingABedDoesNotRemoveADifferentBlockAtThePartnerPosition() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        BlockState base = BlockTypes.STRAW_BED.getDefaultState()
                .withTrait(BlockTraits.CARDINAL_DIRECTION, CardinalDirection.SOUTH)
                .withTrait(BlockTraits.IS_HEAD_PIECE, false);
        world.setState(FOOT, base);
        world.setState(HEAD, BlockStates.STONE);

        BedBlockHandlers.consume(world.block(FOOT));

        assertSame(BlockStates.AIR, world.state(FOOT));
        assertSame(BlockStates.STONE, world.state(HEAD));
    }
}
