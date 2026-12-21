package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockBounceTest {

    @Test
    void aCollisionPartwayThroughTheTickIncludesGravityAndDrag() {
        float rebound = BlockBounce.rebound(-0.8f, -0.4f, 0.08f, 0.98f, 0.75f);

        assertEquals(0.6237f, rebound, 0.000001f);
    }

    @Test
    void restingEntitiesDoNotRepeatedlyBounceFromGravity() {
        assertEquals(0f, BlockBounce.rebound(-0.08f, 0f, 0.08f, 0.98f, 0.75f));
        assertEquals(0f, BlockBounce.rebound(0f, 0f, 0.08f, 0.98f, 0.75f));
        assertEquals(0f, BlockBounce.rebound(0.4f, 0f, 0.08f, 0.98f, 0.75f));
    }

    @Test
    void nonBouncySurfacesStopVerticalMotion() {
        assertEquals(0f, BlockBounce.rebound(-0.8f, -0.4f, 0.08f, 0.98f, 0f));
    }

    @Test
    void verticalCollisionPreservesTheReboundInsteadOfZeroingIt() {
        CloudLevel level = HeadlessServer.level();
        Vector3i floor = Vector3i.from(24, 64, 24);
        level.getChunk(floor);
        BlockState previous = level.getBlockState(floor);
        CloudEntity pig = (CloudEntity) CloudEntityRegistry.get().create(EntityTypes.PIG,
                Location.from(Vector3f.from(24.5f, 65.4f, 24.5f), level));
        try {
            level.setBlockState(floor, BlockStates.SLIME, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            pig.motion = Vector3f.from(0, -0.8f, 0);

            pig.move(pig.motion);

            assertEquals(65f, pig.getY(), 0.00001f);
            assertTrue(pig.getMotion().getY() > 0.8f);
        } finally {
            pig.close();
            level.setBlockState(floor, previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void bedsAndShelfMushroomsShareBouncePropertiesButStrawBedsDoNot() {
        CloudBlockRegistry registry = BlockTestRegistry.get();
        for (BlockType type : List.of(BlockTypes.BED, BlockTypes.SHELF_MUSHROOM)) {
            assertEquals(0.75f, registry.requireComponent(type, BlockComponents.BOUNCE_RESTITUTION).floatValue());
            assertEquals(0.5f, registry.requireComponent(type, BlockComponents.FALL_DISTANCE_REDUCTION).floatValue());
        }

        assertEquals(0f, registry.requireComponent(BlockTypes.STRAW_BED, BlockComponents.BOUNCE_RESTITUTION).floatValue());
        assertEquals(0f, registry.requireComponent(BlockTypes.STRAW_BED, BlockComponents.FALL_DISTANCE_REDUCTION).floatValue());
    }
}
