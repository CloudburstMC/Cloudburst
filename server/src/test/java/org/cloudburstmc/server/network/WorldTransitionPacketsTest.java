package org.cloudburstmc.server.network;

import io.netty.util.ReferenceCountUtil;
import org.cloudburstmc.protocol.bedrock.data.PlayerActionType;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.level.CloudLevel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldTransitionPacketsTest {

    @Test
    void announcesAndAcknowledgesATemporaryDimensionBeforeItsChunks() {
        List<BedrockPacket> packets = new ArrayList<>();
        try {
            WorldTransitionPackets.sendTemporaryDimension(CloudLevel.DIMENSION_OVERWORLD, 42, packets::add);

            ChangeDimensionPacket change = assertInstanceOf(ChangeDimensionPacket.class, packets.get(0));
            assertEquals(CloudLevel.DIMENSION_NETHER, change.getDimension());
            assertTrue(change.isRespawn());
            assertNull(change.getLoadingScreenId());
            assertInstanceOf(StopSoundPacket.class, packets.get(1));

            PlayerActionPacket ready = assertInstanceOf(PlayerActionPacket.class, packets.get(2));
            assertEquals(PlayerActionType.DIMENSION_CHANGE_SUCCESS, ready.getAction());
            assertEquals(42L, ready.getRuntimeEntityId());

            List<BedrockPacket> chunks = packets.subList(3, packets.size());
            assertEquals(49, chunks.size());
            for (BedrockPacket packet : chunks) {
                LevelChunkPacket chunk = assertInstanceOf(LevelChunkPacket.class, packet);
                assertEquals(change.getDimension(), chunk.getDimension());
                assertEquals(0, chunk.getSubChunksLength());
                assertTrue(chunk.getData().isReadable());
            }
        } finally {
            packets.forEach(ReferenceCountUtil::release);
        }
    }
}
