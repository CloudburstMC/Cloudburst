package org.cloudburstmc.server.player;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.TextPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PlayerQuitBroadcastTest {

    @Test
    void connectionLossAnnouncesTheDepartureToOtherPlayers() {
        CloudLevel level = HeadlessServer.level();
        Vector3f position = Vector3f.from(8.5f, 80, 8.5f);
        List<TextPacket> messages = new ArrayList<>();

        TestPlayer observer = TestPlayer.join("QuitObserver", level, position, packet -> {
            if (packet instanceof TextPacket text) {
                messages.add(text);
            }
        });
        try {
            TestPlayer departing = TestPlayer.join("QuitDeparture", level, position);
            try {
                departing.closeClientConnection();
                assertFalse(departing.getPlayer().isConnected());

                observer.tickAfterLevels(HeadlessServer.get().getTick());

                List<TextPacket> departures = messages.stream()
                        .filter(text -> text.getType() == TextPacket.Type.TRANSLATION)
                        .filter(text -> text.getMessage().contains("%multiplayer.player.left"))
                        .toList();
                assertEquals(1, departures.size());
                assertEquals(List.of("QuitDeparture"), departures.getFirst().getParameters());
            } finally {
                departing.leave();
            }
        } finally {
            observer.leave();
        }
    }
}
