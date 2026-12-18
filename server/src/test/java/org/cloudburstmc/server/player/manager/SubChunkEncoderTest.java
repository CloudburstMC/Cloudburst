package org.cloudburstmc.server.player.manager;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkRequestPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubChunkEncoderTest {

    @Test
    void aBlockChangedAfterARequestReachesTheClientAfterTheReply() {
        CloudLevel level = HeadlessServer.level();
        List<BedrockPacket> sent = new ArrayList<>();
        TestPlayer testPlayer = TestPlayer.join("SubChunkOrder", level, Vector3f.from(0.5, 65, 0.5), sent::add);
        Vector3i position = Vector3i.from(2, 70, 2);
        BlockState before = level.getBlockState(position);
        try {
            sent.clear();
            SubChunkRequestPacket request = new SubChunkRequestPacket();
            request.setDimension(level.getDimension());
            request.setSubChunkPosition(Vector3i.from(0, position.getY() >> 4, 0));
            request.getPositionOffsets().add(Vector3i.ZERO);
            testPlayer.receive(request);
            testPlayer.tickBeforeLevels();

            level.setBlockState(position, BlockTypes.WHITE_CONCRETE.getDefaultState(),
                    BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
            testPlayer.tickAfterLevels(HeadlessServer.get().getTick() + 1);

            int reply = indexOf(sent, packet -> packet instanceof SubChunkPacket);
            int update = indexOf(sent, packet -> packet instanceof UpdateBlockPacket change
                    && change.getBlockPosition().equals(position) && change.getDataLayer() == 0);
            assertNotEquals(-1, reply, "The reply was not sent");
            assertNotEquals(-1, update, "The block change was not sent");
            assertTrue(reply < update, "The block change was sent before the older section data");
        } finally {
            level.setBlockState(position, before);
            testPlayer.leave();
        }
    }

    private static int indexOf(List<BedrockPacket> packets, Predicate<BedrockPacket> match) {
        for (int i = 0; i < packets.size(); i++) {
            if (match.test(packets.get(i))) {
                return i;
            }
        }
        return -1;
    }
}
