package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.projectile.Projectile;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CushionPlacementTest {

    private static final Vector3i FLOOR = Vector3i.from(28, 64, 28);

    @Test
    void restsOnASlabSurfaceWithoutRequiringAFullHeightBlock() {
        CloudLevel level = HeadlessServer.level();
        level.getChunk(FLOOR);
        BlockState previous = level.getBlockState(FLOOR);
        EntityCushion cushion = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(Vector3f.from(28.5f, 64.5f, 28.5f), level));
        try {
            BlockState slab = BlockStates.OAK_SLAB.withTrait(BlockTraits.SLAB_SLOT, SlabSlot.BOTTOM);
            level.setBlockState(FLOOR, slab, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);

            assertTrue(cushion.canPlace());
            assertFalse(cushion.canCollide());
            assertFalse(cushion.blocksBuilding());
            assertTrue(cushion.canBeCollidedWith(InterfaceProxy.create(Projectile.class)));
            assertFalse(cushion.canBeCollidedWith(null));

            level.setBlockState(FLOOR, BlockStates.AIR, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertFalse(cushion.canPlace());
        } finally {
            cushion.close();
            level.setBlockState(FLOOR, previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void aCushionCannotBePlacedInsideItsSupport() {
        CloudLevel level = HeadlessServer.level();
        level.getChunk(FLOOR);
        BlockState previous = level.getBlockState(FLOOR);
        EntityCushion cushion = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(Vector3f.from(28.5f, 64.5f, 28.5f), level));
        try {
            level.setBlockState(FLOOR, BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);

            assertFalse(cushion.canPlace());
        } finally {
            cushion.close();
            level.setBlockState(FLOOR, previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }
}
