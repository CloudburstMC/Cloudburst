package org.cloudburstmc.server.player;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.PlayerAuthInputData;
import org.cloudburstmc.protocol.bedrock.packet.PlayerAuthInputPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerLandingTest {

    private static final Vector3i FLOOR = Vector3i.from(8, 64, 8);
    private static final Vector3f GROUND = Vector3f.from(8.5f, 65, 8.5f);

    @Test
    void appliesDamageOnTheFirstInputReachingTheFloor() {
        assertLanding("ExactLanding", GROUND.add(0, 0.5f, 0), false);
    }

    @Test
    void stationaryInputCanCompleteALanding() {
        assertLanding("StillLanding", GROUND, true);
    }

    @Test
    void ignoresAReportedGroundCollisionWithoutSupport() {
        CloudLevel level = HeadlessServer.level();
        Vector3f air = GROUND.add(0, 2, 0);
        TestPlayer testPlayer = TestPlayer.join("UnsupportedFall", level, air);
        try {
            CloudPlayer player = prepare(testPlayer);
            float health = player.getHealth();

            receiveInput(testPlayer, air, 1, true);

            assertFalse(player.isOnGround());
            assertEquals(8f, player.getFallDistance());
            assertEquals(health, player.getHealth());
        } finally {
            testPlayer.leave();
        }
    }

    private static void assertLanding(String name, Vector3f start, boolean reportedGround) {
        CloudLevel level = HeadlessServer.level();
        TestPlayer testPlayer = TestPlayer.join(name, level, start);
        BlockState previous = level.getBlockState(FLOOR);
        try {
            level.setBlockState(FLOOR, BlockStates.STONE);
            CloudPlayer player = prepare(testPlayer);
            float health = player.getHealth();

            receiveInput(testPlayer, GROUND, 1, reportedGround);

            assertTrue(player.isOnGround());
            assertEquals(FLOOR, player.getSupportingBlockPosition().orElseThrow());
            assertEquals(0f, player.getFallDistance());
            float landedHealth = player.getHealth();
            assertTrue(landedHealth < health);
            assertSame(DamageTypes.FALL, player.getLastDamageCause().getDamageType());

            receiveInput(testPlayer, GROUND, 2, true);

            assertEquals(landedHealth, player.getHealth());
        } finally {
            level.setBlockState(FLOOR, previous);
            testPlayer.leave();
        }
    }

    private static CloudPlayer prepare(TestPlayer testPlayer) {
        CloudPlayer player = testPlayer.getPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.setFallDistance(8);
        return player;
    }

    private static void receiveInput(TestPlayer testPlayer, Vector3f feet, long tick, boolean reportedGround) {
        CloudPlayer player = testPlayer.getPlayer();
        PlayerAuthInputPacket packet = new PlayerAuthInputPacket();
        packet.setTick(tick);
        packet.setPosition(feet.add(0, player.getBaseOffset(), 0));
        packet.setRotation(Vector3f.ZERO);
        packet.setDelta(feet.sub(player.getPosition()));
        if (reportedGround) {
            packet.getInputData().add(PlayerAuthInputData.VERTICAL_COLLISION);
        }

        testPlayer.receive(packet);
        testPlayer.tickBeforeLevels();
    }
}
