package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LeafLitterTest {

    @Test
    void addingSegmentsKeepsTheOriginalDirectionAndIncreasesSurvivalLoot() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Vector3i position = Vector3i.from(0, 64, 0);
        world.setState(position.sub(0, 1, 0), BlockStates.STONE);

        BlockState item = BlockTypes.LEAF_LITTER.getDefaultState();
        BlockState state = item.withTrait(BlockTraits.GROWTH, 0);

        for (int count = 1; count <= 4; count++) {
            world.setState(position, state);
            Block litter = world.block(position);
            List<ItemStack> drops = litter.getComponents().require(BlockComponents.GET_LOOT)
                    .execute(litter, BlockLootContext.empty(new Random(0)));

            assertEquals(Collections.nCopies(count, ItemStack.from(item)), drops);

            if (count < 4) {
                BlockState next = litter.getComponents().require(BlockComponents.RESOLVE_PLACEMENT_STATE)
                        .execute(item, litter, null, Direction.UP, Vector3f.ZERO);
                assertEquals(state.withTrait(BlockTraits.GROWTH, count), next);
                state = next;
            }
        }
    }
}
