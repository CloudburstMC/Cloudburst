package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityState;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.CloudBlockSnapshot;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlockSnapshotUpdateTest {

    @Test
    void snapshotWritesPreserveBothLayersAndHonorSuppressedPhysics() {
        CloudLevel level = HeadlessServer.level();
        Vector3i position = Vector3i.from(520, 120, 520);
        BlockSnapshot original = level.getBlock(position).snapshot();
        CloudBlockSnapshot sand = new CloudBlockSnapshot(BlockTypes.SAND.getDefaultState(), BlockStates.AIR);
        CloudBlockSnapshot wetFence = new CloudBlockSnapshot(BlockTypes.OAK_FENCE.getDefaultState(), BlockStates.WATER);

        try {
            assertTrue(level.setBlockState(position, sand, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS));
            level.doTick(3);
            assertSame(sand.getState(), level.getBlockState(position));
            assertTrue(level.setBlockState(position, wetFence, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS));
            assertSame(wetFence.getState(), level.getBlockState(position));
            assertSame(BlockStates.WATER, level.getBlockState(position, BlockLayer.SECONDARY));
            assertFalse(level.setBlockState(position, wetFence, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS));
        } finally {
            level.setBlockState(position, original, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void callbacksObserveTheFinalLayerPairAndRespectTheSameFlagsAsSingleLayerWrites() {
        CloudLevel level = HeadlessServer.level();
        Vector3i wet = Vector3i.from(540, 120, 540);
        Vector3i dry = wet.add(4, 0, 0);
        Vector3i suppressed = wet.add(8, 0, 0);
        BlockSnapshot originalWet = level.getBlock(wet).snapshot();
        BlockSnapshot originalDry = level.getBlock(dry).snapshot();
        BlockSnapshot originalSuppressed = level.getBlock(suppressed).snapshot();
        BlockState coral = BlockTypes.TUBE_CORAL.getDefaultState();

        try {
            level.setBlockState(wet, new CloudBlockSnapshot(coral, BlockStates.WATER), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);
            assertSame(coral, level.getBlockState(wet));
            assertSame(BlockStates.WATER, level.getBlockState(wet, BlockLayer.SECONDARY));
            assertFalse(level.isUpdateScheduled(wet, BlockTypes.TUBE_CORAL));

            level.setBlockState(dry, coral, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);
            assertTrue(level.isUpdateScheduled(dry, BlockTypes.TUBE_CORAL));

            level.setBlockState(suppressed, new CloudBlockSnapshot(coral, BlockStates.AIR),
                    BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertFalse(level.isUpdateScheduled(suppressed, BlockTypes.TUBE_CORAL));
        } finally {
            level.setBlockState(wet, originalWet, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(dry, originalDry, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(suppressed, originalSuppressed, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void secondaryOnlyChangesKeepBlockEntityContentsAndReplacingTheHostRemovesThem() {
        CloudLevel level = HeadlessServer.level();
        Vector3i position = Vector3i.from(560, 120, 560);
        BlockSnapshot original = level.getBlock(position).snapshot();
        BlockState chest = BlockTypes.CHEST.getDefaultState();

        try {
            level.setBlockState(position, new CloudBlockSnapshot(chest, BlockStates.AIR),
                    BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            BlockEntity entity = level.getBlockEntity(position);
            assertNotNull(entity);
            BlockEntityState named = entity.createSnapshot().orElseThrow().createState();
            named.setCustomName("Saved contents");
            named.createSnapshot().applyTo(entity);

            level.setBlockState(position, new CloudBlockSnapshot(chest, BlockStates.WATER),
                    BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertSame(entity, level.getBlockEntity(position));
            assertEquals("Saved contents", entity.createSnapshot().orElseThrow().createState().getCustomName());

            level.setBlockState(position, new CloudBlockSnapshot(BlockTypes.STONE.getDefaultState(), BlockStates.AIR),
                    BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertTrue(entity.isClosed());
            assertNull(level.getBlockEntity(position));
        } finally {
            level.setBlockState(position, original, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }
}
