package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EntityLandingTest {

    @Test
    void resolvesShortAndFullHeightLandingSurfaces() {
        CloudEntity entity = entity(Vector3f.from(0.5f, 64.9375f, 0.5f));
        assertEquals(Vector3i.from(0, 64, 0), entity.getLandingBlockPosition());
        entity.position = Vector3f.from(0.5f, 65, 0.5f);
        assertEquals(Vector3i.from(0, 64, 0), entity.getLandingBlockPosition());
        entity.position = Vector3f.from(-0.5f, -1.0625f, -0.5f);
        assertEquals(Vector3i.from(-1, -2, -1), entity.getLandingBlockPosition());
    }

    @Test
    void prefersTheActualSupportWhenLandingOffCenter() {
        CloudEntity entity = entity(Vector3f.from(0.05f, 64.9375f, 0.5f));
        entity.setSupportingBlockPosition(Vector3i.from(-1, 64, 0));
        assertEquals(Vector3i.from(-1, 64, 0), entity.getLandingBlockPosition());
    }

    @Test
    void thinCoveringUsesTheBlockBelowForFootstepEffects() {
        CloudLevel level = HeadlessServer.level();
        Vector3i carpet = Vector3i.from(0, 65, 0);
        Vector3i floor = carpet.add(0, -1, 0);
        level.getChunk(carpet);
        BlockState previousCarpet = level.getBlockState(carpet);
        BlockState previousFloor = level.getBlockState(floor);
        CloudEntity entity = (CloudEntity) CloudEntityRegistry.get().create(EntityTypes.PIG,
                Location.from(Vector3f.from(0.5f, 65.0625f, 0.5f), level));
        try {
            level.setBlockState(floor, BlockStates.BRITTLE_ICE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(carpet, BlockStates.WHITE_CARPET, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            entity.setSupportingBlockPosition(carpet);

            assertEquals(floor, entity.getLandingBlockPosition());
        } finally {
            entity.close();
            level.setBlockState(carpet, previousCarpet, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(floor, previousFloor, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void tallFencesWallsAndGatesKeepTheirSupportingPosition() {
        CloudLevel level = HeadlessServer.level();
        Vector3i support = Vector3i.from(0, 64, 0);
        level.getChunk(support);
        BlockState previous = level.getBlockState(support);
        CloudEntity entity = (CloudEntity) CloudEntityRegistry.get().create(EntityTypes.PIG,
                Location.from(Vector3f.from(0.5f, 65.5f, 0.5f), level));
        try {
            entity.setSupportingBlockPosition(support);

            for (BlockState state : new BlockState[]{BlockStates.OAK_FENCE, BlockStates.COBBLESTONE_WALL, BlockStates.OAK_FENCE_GATE}) {
                level.setBlockState(support, state, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);

                assertEquals(support, entity.getLandingBlockPosition(), state.toString());
            }
        } finally {
            entity.close();
            level.setBlockState(support, previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void tracksAndClearsFallsBelowZero() {
        CloudEntity entity = entity(Vector3f.from(0, -20, 0));
        entity.position = Vector3f.from(0, -18.75f, 0);
        entity.updateFallState(false);
        entity.position = Vector3f.from(0, -19.5f, 0);
        entity.updateFallState(false);
        assertEquals(0.75f, entity.getFallDistance());
        entity.resetFallDistance();
        assertEquals(0, entity.getFallDistance());
        entity.position = Vector3f.from(0, -20, 0);
        entity.updateFallState(false);
        assertEquals(0.5f, entity.getFallDistance());
        entity.updateFallState(true);
        assertEquals(0, entity.getFallDistance());
    }

    @Test
    void landingHookReceivesTheDistanceIncludingTheLastStep() {
        Vector3f start = Vector3f.from(0, 10, 0);
        float[] landedDistance = {-1f};
        CloudEntity entity = new CloudEntity(EntityTypes.PIG, Location.from(start, InterfaceProxy.create(Level.class))) {
            @Override
            protected void onLanding(float fallDistance) {
                landedDistance[0] = fallDistance;
            }
        };
        entity.position = start;
        entity.resetFallDistance();
        entity.position = Vector3f.from(0, 7, 0);
        entity.updateFallState(false);
        entity.position = Vector3f.from(0, 6, 0);

        entity.updateFallState(true);

        assertEquals(4f, landedDistance[0]);
        assertEquals(0f, entity.getFallDistance());
    }

    private static CloudEntity entity(Vector3f position) {
        CloudEntity entity = new CloudEntity(EntityTypes.PIG,
                Location.from(position, InterfaceProxy.create(Level.class))) {
            @Override
            protected void onLanding(float distance) {
            }
        };
        entity.position = position;
        entity.resetFallDistance();
        return entity;
    }

    @Test
    void clearsTheTrajectoryBeforeLandingCallbacksAndKeepsTheirNewFallState() {
        float[] observed = {-1, -1};
        CloudEntity entity = new CloudEntity(EntityTypes.PIG,
                Location.from(Vector3f.from(0, 10, 0), InterfaceProxy.create(Level.class))) {
            @Override
            protected void onLanding(float distance) {
                observed[0] = distance;
                observed[1] = this.getFallDistance();
                this.setFallDistance(2);
            }
        };
        entity.position = Vector3f.from(0, 10, 0);
        entity.resetFallDistance();
        entity.position = Vector3f.from(0, 6, 0);
        entity.updateFallState(true);

        assertEquals(4, observed[0]);
        assertEquals(0, observed[1]);
        assertEquals(2, entity.getFallDistance());
        entity.position = Vector3f.from(0, 5, 0);
        entity.updateFallState(false);
        assertEquals(3, entity.getFallDistance());
    }
}
