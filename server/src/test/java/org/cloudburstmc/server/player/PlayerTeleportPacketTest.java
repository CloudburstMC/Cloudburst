package org.cloudburstmc.server.player;

import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTeleportPacketTest {

    @Test
    void acceptedTeleportsPreserveTheirCauseOnTheWire() {
        CloudLevel level = HeadlessServer.level();
        Vector3f origin = Vector3f.from(8.5f, 80, 8.5f);
        List<BedrockPacket> packets = new ArrayList<>();
        TestPlayer connection = TestPlayer.join("TeleportCause", level, origin, packets::add);
        try {
            CloudPlayer player = connection.getPlayer();
            Map<TeleportCause, MovePlayerPacket.TeleportationCause> causes = Map.of(
                    TeleportCause.CHORUS_FRUIT, MovePlayerPacket.TeleportationCause.CHORUS_FRUIT,
                    TeleportCause.COMMAND, MovePlayerPacket.TeleportationCause.COMMAND,
                    TeleportCause.ENDER_PEARL, MovePlayerPacket.TeleportationCause.PROJECTILE,
                    TeleportCause.PLUGIN, MovePlayerPacket.TeleportationCause.BEHAVIOR
            );

            for (Map.Entry<TeleportCause, MovePlayerPacket.TeleportationCause> entry : causes.entrySet()) {
                packets.clear();
                Vector3f destination = player.getPosition().add(1, 0, 0);
                assertTrue(player.teleport(Location.from(destination, level), entry.getKey()));
                assertTrue(player.acknowledgeTeleport(destination));
                connection.tickAfterLevels(HeadlessServer.get().getTick() + 1);

                MovePlayerPacket movement = packets.stream()
                        .filter(MovePlayerPacket.class::isInstance)
                        .map(MovePlayerPacket.class::cast)
                        .filter(packet -> packet.getMode() == MovePlayerPacket.Mode.TELEPORT)
                        .findFirst()
                        .orElseThrow();

                assertEquals(entry.getValue(), movement.getTeleportationCause());
                assertEquals(destination.add(0, player.getBaseOffset(), 0), movement.getPosition());
                if (entry.getKey() == TeleportCause.CHORUS_FRUIT) {
                    assertEquals(1, movement.getEntityType());
                }
            }
        } finally {
            connection.leave();
        }
    }
}
