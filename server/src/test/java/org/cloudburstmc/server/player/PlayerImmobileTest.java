package org.cloudburstmc.server.player;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerImmobileTest {

    private static final Vector3f START = Vector3f.from(8.5f, 80, 40.5f);

    @Test
    void immobilePlayersKeepTheirPositionAndCanStillTurn() {
        TestPlayer testPlayer = TestPlayer.join("ImmobileMover", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            player.setImmobile(true);

            receiveInput(testPlayer, START.add(0.5f, 0, 0), 90, 1);

            assertEquals(START, player.getPosition());
            assertEquals(90, player.getYaw());
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void releasedPlayersMoveAgain() {
        TestPlayer testPlayer = TestPlayer.join("ReleasedMover", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            player.setImmobile(true);
            player.setImmobile(false);

            Vector3f moved = START.add(0.5f, 0, 0);
            receiveInput(testPlayer, moved, 0, 1);

            assertEquals(moved, player.getPosition());
        } finally {
            testPlayer.leave();
        }
    }

    private static void receiveInput(TestPlayer testPlayer, Vector3f feet, float yaw, long tick) {
        CloudPlayer player = testPlayer.getPlayer();
        PlayerAuthInputPacket packet = new PlayerAuthInputPacket();
        packet.setTick(tick);
        packet.setPosition(feet.add(0, player.getBaseOffset(), 0));
        packet.setRotation(Vector3f.from(0, yaw, 0));
        packet.setDelta(feet.sub(player.getPosition()));

        testPlayer.receive(packet);
        testPlayer.tickBeforeLevels();
    }
}
