package org.cloudburstmc.server.player;

import org.cloudburstmc.api.player.InputPermission;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.NetworkStackLatencyPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerInputPermissionTest {

    private static final Vector3f START = Vector3f.from(8.5f, 80, 40.5f);
    private static final Vector2f FORWARD = Vector2f.from(0, 1);

    @Test
    void walkingWithLockedMovementIsCorrected() {
        TestPlayer testPlayer = TestPlayer.join("LockedWalker", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            deny(testPlayer, InputPermission.MOVEMENT);

            receiveInput(testPlayer, START.add(0, 0, 0.5f), FORWARD, 0, 1);

            assertEquals(START, player.getPosition());
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void gravityStillMovesAPlayerWithLockedMovement() {
        TestPlayer testPlayer = TestPlayer.join("LockedFaller", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            deny(testPlayer, InputPermission.MOVEMENT);

            Vector3f fallen = START.sub(0, 0.5f, 0);
            receiveInput(testPlayer, fallen, Vector2f.ZERO, 0, 1);

            assertEquals(fallen, player.getPosition());
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void walkingSentBeforeTheClientReceivesTheLockIsAccepted() {
        TestPlayer testPlayer = TestPlayer.join("LockingWalker", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            player.setInputPermission(InputPermission.MOVEMENT, false);

            Vector3f moved = START.add(0, 0, 0.5f);
            receiveInput(testPlayer, moved, FORWARD, 0, 1);

            assertEquals(moved, player.getPosition());
            assertFalse(player.isInputLocked(InputPermission.MOVEMENT));
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void lockedCameraKeepsItsRotation() {
        TestPlayer testPlayer = TestPlayer.join("LockedLooker", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            float yaw = player.getYaw();
            deny(testPlayer, InputPermission.CAMERA);

            receiveInput(testPlayer, START, Vector2f.ZERO, yaw + 90, 1);

            assertEquals(yaw, player.getYaw());
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void allowedPlayersWalkAgain() {
        TestPlayer testPlayer = TestPlayer.join("ReleasedWalker", HeadlessServer.level(), START);
        try {
            CloudPlayer player = testPlayer.getPlayer();
            deny(testPlayer, InputPermission.MOVEMENT);
            player.setInputPermission(InputPermission.MOVEMENT, true);

            Vector3f moved = START.add(0, 0, 0.5f);
            receiveInput(testPlayer, moved, FORWARD, 0, 1);

            assertEquals(moved, player.getPosition());
            assertTrue(player.hasInputPermission(InputPermission.MOVEMENT));
        } finally {
            testPlayer.leave();
        }
    }

    /**
     * Denies an input and replies to the latency packet sent with the lock, as the client does once it has the lock.
     */
    private static void deny(TestPlayer testPlayer, InputPermission permission) {
        CloudPlayer player = testPlayer.getPlayer();
        player.setInputPermission(permission, false);

        NetworkStackLatencyPacket reply = new NetworkStackLatencyPacket();
        reply.setTimestamp(System.currentTimeMillis());
        testPlayer.receive(reply);
        testPlayer.tickBeforeLevels();
        assertTrue(player.isInputLocked(permission));
    }

    private static void receiveInput(TestPlayer testPlayer, Vector3f feet, Vector2f motion, float yaw, long tick) {
        CloudPlayer player = testPlayer.getPlayer();
        PlayerAuthInputPacket packet = new PlayerAuthInputPacket();
        packet.setTick(tick);
        packet.setPosition(feet.add(0, player.getBaseOffset(), 0));
        packet.setRotation(Vector3f.from(0, yaw, 0));
        packet.setDelta(feet.sub(player.getPosition()));
        packet.setMotion(motion);

        testPlayer.receive(packet);
        testPlayer.tickBeforeLevels();
    }
}
