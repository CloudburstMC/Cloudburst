package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ShelfMushroomBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);

    @Test
    void attachesToEachHorizontalSupportAndBreaksWhenItIsRemoved() {
        for (Direction outward : Direction.Plane.HORIZONTAL) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            Vector3i support = outward.getOpposite().relative(POSITION);
            world.setState(support, BlockStates.STONE);
            Block target = world.block(POSITION);

            BlockState placed = ShelfMushroomBlockHandlers.RESOLVE_PLACEMENT_STATE.execute(
                    BlockTypes.SHELF_MUSHROOM.getDefaultState(), target, null, outward, Vector3f.ZERO);

            assertNotNull(placed);
            assertSame(outward, placed.ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection());
            world.setState(POSITION, placed);
            assertTrue(ShelfMushroomBlockHandlers.CAN_SURVIVE.execute(world.block(POSITION)));

            world.setState(support, BlockStates.AIR);
            Block mushroom = world.block(POSITION);
            assertSame(BlockStates.AIR, mushroom.requireComponent(BlockComponents.UPDATE_SHAPE)
                    .execute(mushroom, outward.getOpposite(), world.block(support)));
        }
    }

    @Test
    void cannotAttachToTheFloorOrCeiling() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(POSITION.sub(0, 1, 0), BlockStates.STONE);
        world.setState(POSITION.add(0, 1, 0), BlockStates.STONE);

        assertNull(ShelfMushroomBlockHandlers.RESOLVE_PLACEMENT_STATE.execute(
                BlockTypes.SHELF_MUSHROOM.getDefaultState(), world.block(POSITION), null, Direction.UP, Vector3f.ZERO));
    }

    @Test
    void boneMealGrowsOnceAndPreservesFacing() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        BlockState small = BlockTypes.SHELF_MUSHROOM.getDefaultState()
                .withTrait(BlockTraits.CARDINAL_DIRECTION, Direction.EAST.getCardinalDirection());
        world.setState(POSITION, small);
        Block mushroom = world.block(POSITION);

        FertilizationResult result = mushroom.requireComponent(BlockComponents.FERTILIZE)
                .execute(mushroom, null, new Random(0));

        assertEquals(1, result.changes().size());
        BlockState large = result.changes().getFirst().getState();
        assertEquals(1, large.ensureTrait(BlockTraits.SHELF_MUSHROOM_GROWTH).intValue());
        assertSame(small.ensureTrait(BlockTraits.CARDINAL_DIRECTION), large.ensureTrait(BlockTraits.CARDINAL_DIRECTION));

        world.setState(POSITION, large);
        assertFalse(ShelfMushroomBlockHandlers.FERTILIZE.execute(world.block(POSITION), null, new Random(0)).succeeded());
    }

    @Test
    void matureMushroomsDropTwoItems() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        for (int growth = 0; growth <= 1; growth++) {
            world.setState(POSITION, BlockTypes.SHELF_MUSHROOM.getDefaultState().withTrait(BlockTraits.SHELF_MUSHROOM_GROWTH, growth));
            Block mushroom = world.block(POSITION);

            assertEquals(List.of(ItemStack.from(BlockTypes.SHELF_MUSHROOM.getDefaultState()).withCount(growth + 1)),
                    mushroom.requireComponent(BlockComponents.GET_LOOT)
                            .execute(mushroom, BlockLootContext.empty(new Random(0))));
        }
    }
}
