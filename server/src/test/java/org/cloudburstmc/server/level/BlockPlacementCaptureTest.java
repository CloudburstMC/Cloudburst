package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityState;
import org.cloudburstmc.api.event.block.BlockMultiPlaceEvent;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlockPlacementCaptureTest {

    @Test
    void rollbackRestoresEveryPositionAndListsThePrimaryPositionFirst() {
        CloudLevel level = HeadlessServer.level();
        Vector3i lower = Vector3i.from(9, 91, 9);
        Vector3i upper = lower.add(0, 1, 0);
        BlockState originalLower = level.getBlockState(lower);
        BlockState originalUpper = level.getBlockState(upper);
        BlockPlacementCapture capture = new BlockPlacementCapture();

        try {
            capture.capture(level, upper, BlockUpdateFlags.DEFAULT);
            capture.capture(level, lower, BlockUpdateFlags.DEFAULT);
            level.setBlockState(upper, BlockTypes.STONE.getDefaultState(), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(lower, BlockTypes.STONE.getDefaultState(), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);

            List<Block> replaced = capture.replacedBlocks(level, lower);
            assertEquals(2, replaced.size());
            assertEquals(lower, replaced.getFirst().getPosition());
            assertSame(originalLower, replaced.getFirst().getState());
            assertThrows(UnsupportedOperationException.class, replaced::clear);
            BlockMultiPlaceEvent event = new BlockMultiPlaceEvent(
                    replaced, level.getBlock(lower.add(1, 0, 0)),
                    ItemStack.EMPTY,
                    InterfaceProxy.create(Player.class),
                    true, EquipmentSlot.MAIN_HAND);
            assertEquals(lower, event.getBlockPlaced().getPosition());
            assertSame(BlockTypes.STONE.getDefaultState(), event.getBlockPlaced().getState());
            assertSame(replaced.getFirst(), event.getBlockReplacedState());
            assertEquals(lower, event.getBlockReplacedState().getPosition());
            assertSame(originalLower, event.getBlockReplacedState().getState());
            assertEquals(replaced, event.getReplacedBlockStates());
            assertThrows(UnsupportedOperationException.class, event.getReplacedBlockStates()::clear);


            capture.rollback(level);

            assertSame(originalLower, level.getBlockState(lower));
            assertSame(originalUpper, level.getBlockState(upper));
        } finally {
            level.setBlockState(lower, originalLower, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(upper, originalUpper, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void rollbackRestoresCapturedBlockEntityContents() {
        CloudLevel level = HeadlessServer.level();
        Vector3i position = Vector3i.from(10, 91, 10);
        BlockState original = level.getBlockState(position);

        try {
            level.setBlockState(position, BlockTypes.CHEST.getDefaultState(), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            BlockEntity entity = level.getBlockEntity(position);
            assertNotNull(entity);
            BlockEntityState named = entity.createSnapshot().orElseThrow().createState();
            named.setCustomName("Original contents");
            named.createSnapshot().applyTo(entity);

            BlockPlacementCapture capture = new BlockPlacementCapture();
            capture.capture(level, position, BlockUpdateFlags.DEFAULT);
            level.setBlockState(position, BlockTypes.STONE.getDefaultState(), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            capture.rollback(level);

            BlockEntity restored = level.getBlockEntity(position);
            assertNotNull(restored);
            assertEquals("Original contents", restored.createSnapshot().orElseThrow().createState().getCustomName());
        } finally {
            level.setBlockState(position, original, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }
}
