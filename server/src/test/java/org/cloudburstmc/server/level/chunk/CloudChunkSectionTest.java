package org.cloudburstmc.server.level.chunk;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CloudChunkSectionTest {

    @Test
    void randomTickReadsTheCurrentStateAfterOxidation() {
        CloudChunkSection section = new CloudChunkSection(BlockTestRegistry.get());
        BlockState weathered = BlockTypes.WEATHERED_COPPER_CHEST.getDefaultState();
        BlockState oxidized = BlockTypes.OXIDIZED_COPPER_CHEST.getDefaultState();
        section.setBlockState(0, 0, 0, weathered);
        section.setBlockState(1, 0, 0, weathered);
        assertSame(weathered, section.getRandomTickingState(0, 0, 0));

        section.setBlockState(0, 0, 0, oxidized);
        assertNull(section.getRandomTickingState(0, 0, 0));
        assertSame(weathered, section.getRandomTickingState(1, 0, 0));
        assertTrue(section.isRandomlyTicking());

        section.setBlockState(1, 0, 0, oxidized);
        assertNull(section.getRandomTickingState(1, 0, 0));
        assertFalse(section.isRandomlyTicking());
    }

    @Test
    void networkWriteShowsClientStatesWithoutChangingTheSection() {
        CloudChunkSection section = new CloudChunkSection(BlockTestRegistry.get());
        section.setBlockState(1, 2, 3, BlockTypes.MOVING_BLOCK.getDefaultState());
        section.setBlockState(4, 5, 6, BlockStates.STONE);
        CloudChunkSection shown = new CloudChunkSection(BlockTestRegistry.get());
        shown.setBlockState(1, 2, 3, BlockTypes.PISTON_ARM_COLLISION.getDefaultState());
        shown.setBlockState(4, 5, 6, BlockStates.STONE);

        ByteBuf written = Unpooled.buffer();
        ByteBuf expected = Unpooled.buffer();
        try {
            section.writeToNetwork(written, 4, Map.of(CloudChunkSection.blockIndex(1, 2, 3),
                    BlockTypes.PISTON_ARM_COLLISION.getDefaultState()));
            shown.writeToNetwork(expected, 4, Map.of());
            assertTrue(ByteBufUtil.equals(expected, written));
            assertSame(BlockTypes.MOVING_BLOCK.getDefaultState(), section.getBlockState(1, 2, 3, BlockLayer.PRIMARY));
        } finally {
            written.release();
            expected.release();
        }
    }
}
