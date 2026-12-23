package org.cloudburstmc.server.player;

import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.PlayerFogPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlayerFogStackTest {

    private static final Vector3f START = Vector3f.from(8.5f, 80, 40.5f);
    private static final Identifier LEVEL_FOG = Identifier.from("test", "level");
    private static final Identifier PLAYER_FOG = Identifier.from("test", "player");

    private final CloudLevel level = HeadlessServer.level();
    private final List<List<String>> sent = new ArrayList<>();

    @AfterEach
    void clearLevelFog() {
        this.level.setFogStack(List.of());
    }

    @Test
    void joiningPlayersReceiveTheLevelFogOnce() {
        this.level.setFogStack(List.of(LEVEL_FOG));
        TestPlayer testPlayer = this.join("FogJoiner");
        try {
            testPlayer.getPlayer().refreshFogStack();
            testPlayer.tickAfterLevels(HeadlessServer.get().getTick() + 1);

            assertEquals(List.of(List.of("test:level")), this.sent);
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void playerFogReplacesTheLevelFogUntilItIsCleared() {
        TestPlayer testPlayer = this.join("FogOverride");
        try {
            CloudPlayer player = testPlayer.getPlayer();
            player.setFogStack(List.of(PLAYER_FOG));
            this.level.setFogStack(List.of(LEVEL_FOG));
            player.setFogStack(List.of());
            this.level.setFogStack(List.of());
            testPlayer.tickAfterLevels(HeadlessServer.get().getTick() + 1);

            assertEquals(List.of(List.of("test:player"), List.of("test:level"), List.of()), this.sent);
        } finally {
            testPlayer.leave();
        }
    }

    @Test
    void rejectsMoreFogThanTheClientAccepts() {
        assertThrows(IllegalArgumentException.class, () -> this.level.setFogStack(Collections.nCopies(17, LEVEL_FOG)));
    }

    private TestPlayer join(String name) {
        return TestPlayer.join(name, this.level, START, packet -> {
            if (packet instanceof PlayerFogPacket fog) {
                this.sent.add(List.copyOf(fog.getFogStack()));
            }
        });
    }
}
