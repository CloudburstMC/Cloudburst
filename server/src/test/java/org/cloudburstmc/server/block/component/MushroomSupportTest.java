package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MushroomSupportTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);

    @Test
    void bothMushroomsRequireSupportAtTheBottomCenter() {
        for (BlockType type : List.of(BlockTypes.BROWN_MUSHROOM, BlockTypes.RED_MUSHROOM)) {
            BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
            world.setState(POSITION, type.getDefaultState());
            Block mushroom = world.block(POSITION);

            assertFalse(mushroom.requireComponent(BlockComponents.CAN_SURVIVE).execute(mushroom));

            world.setState(POSITION.sub(0, 1, 0), BlockStates.STONE);
            assertTrue(mushroom.requireComponent(BlockComponents.CAN_SURVIVE).execute(mushroom));

            world.setState(POSITION.sub(0, 1, 0),
                    BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, SlabSlot.BOTTOM));
            assertFalse(mushroom.requireComponent(BlockComponents.CAN_SURVIVE).execute(mushroom));
        }
    }
}
