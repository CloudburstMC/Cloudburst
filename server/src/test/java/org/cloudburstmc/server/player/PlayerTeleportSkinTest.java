package org.cloudburstmc.server.player;

import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.AddPlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerListPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerSkinPacket;
import org.cloudburstmc.protocol.bedrock.packet.RemoveEntityPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTeleportSkinTest {

    @Test
    void sameWorldTeleportRetainsPlayersInReadyChunks() {
        CloudLevel level = HeadlessServer.level();
        Vector3f spawn = Vector3f.from(8.5f, 80, 8.5f);
        Vector3f belowSpawn = spawn.add(0, -20, 0);
        TestPlayer target = TestPlayer.join("SkinTarget", level, spawn);
        try {
            List<BedrockPacket> packets = new ArrayList<>();
            TestPlayer viewer = TestPlayer.join("SkinViewer", level, belowSpawn, packets::add);
            try {
                assertSkinBeforeSpawn(packets, target.getPlayer());
                packets.clear();

                assertTrue(viewer.getPlayer().teleportWithoutEvent(Location.from(spawn, 0, 0, level)));
                assertTrue(viewer.getPlayer().acknowledgeTeleport(spawn));
                viewer.tickAfterLevels(HeadlessServer.get().getTick() + 1);

                assertTrue(packets.stream().anyMatch(packet ->
                        packet instanceof MovePlayerPacket move && move.getMode() == MovePlayerPacket.Mode.TELEPORT));
                assertRetainedPlayer(packets, target.getPlayer());
            } finally {
                viewer.leave();
            }
        } finally {
            target.leave();
        }
    }

    private static void assertRetainedPlayer(List<BedrockPacket> packets, CloudPlayer target) {
        UUID targetId = target.getServerId();
        for (BedrockPacket packet : packets) {
            assertFalse(packet instanceof RemoveEntityPacket remove
                    && remove.getUniqueEntityId() == target.getUniqueId());
            assertFalse(packet instanceof AddPlayerPacket add && targetId.equals(add.getUuid()));
            assertFalse(packet instanceof PlayerSkinPacket skin && targetId.equals(skin.getUuid()));
            if (packet instanceof PlayerListPacket list) {
                assertTrue(list.getEntries().stream().noneMatch(entry -> targetId.equals(entry.getUuid())));
            }
        }
    }

    private static void assertSkinBeforeSpawn(List<BedrockPacket> packets, CloudPlayer target) {
        UUID targetId = target.getServerId();
        boolean hasListedSkin = false;
        boolean spawned = false;

        for (BedrockPacket packet : packets) {
            assertFalse(packet instanceof PlayerSkinPacket skin && targetId.equals(skin.getUuid()));
            if (packet instanceof PlayerListPacket list) {
                for (PlayerListPacket.Entry entry : list.getEntries()) {
                    if (targetId.equals(entry.getUuid())) {
                        assertEquals(PlayerListPacket.Action.ADD, entry.getAction());
                        assertEquals(target.getSerializedSkin(), entry.getSkin());
                        hasListedSkin = true;
                    }
                }
            } else if (packet instanceof AddPlayerPacket add && targetId.equals(add.getUuid())) {
                assertTrue(hasListedSkin);
                spawned = true;
            }
        }

        assertTrue(spawned);
    }
}
