package org.cloudburstmc.server.network;

import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.GameType;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketType;
import org.cloudburstmc.protocol.bedrock.packet.SetPlayerGameTypePacket;
import org.cloudburstmc.protocol.bedrock.packet.StartGamePacket;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CloudPlayerInitializationPacketsTest {

    private final List<BedrockPacketType> sentPackets = new ArrayList<>();
    private TestPlayer connection;

    @BeforeEach
    void join() {
        this.connection = TestPlayer.join("InitPackets", HeadlessServer.level(),
                Vector3f.from(8.5f, 80, 8.5f), packet -> this.sentPackets.add(packet.getPacketType()));
    }

    @AfterEach
    void leave() {
        if (this.connection != null) {
            this.connection.leave();
        }
    }

    @Test
    void loginSendsWorldDefinitionsInInitializationOrder() {
        int schemaCount = VanillaEntityProperties.createPackets().size();
        List<BedrockPacketType> expected = new ArrayList<>(List.of(
                BedrockPacketType.JIGSAW_STRUCTURE_DATA,
                BedrockPacketType.VOXEL_SHAPES,
                BedrockPacketType.START_GAME));
        expected.addAll(Collections.nCopies(schemaCount, BedrockPacketType.SYNC_ENTITY_PROPERTY));
        expected.add(BedrockPacketType.ITEM_COMPONENT);
        expected.add(BedrockPacketType.BIOME_DEFINITIONS_LIST);
        expected.add(BedrockPacketType.AVAILABLE_ENTITY_IDENTIFIERS);

        int first = this.sentPackets.indexOf(BedrockPacketType.JIGSAW_STRUCTURE_DATA);
        assertTrue(first >= 0);
        assertTrue(schemaCount > 0);
        assertEquals(expected, this.sentPackets.subList(first, first + expected.size()));
        assertEquals(schemaCount, Collections.frequency(this.sentPackets, BedrockPacketType.SYNC_ENTITY_PROPERTY));
        assertEquals(1, Collections.frequency(this.sentPackets, BedrockPacketType.START_GAME));
    }

    @Test
    void startGameEncodesPitchBeforeYaw() {
        CloudPlayer player = this.connection.getPlayer();
        player.setRotation(137, -23);

        StartGamePacket packet = startGame(CloudPlayerInitializationPackets.create(player));

        assertEquals(Vector2f.from(-23, 137), packet.getRotation());
    }

    @Test
    void startGameDescribesThePlayersEntityAndWorld() {
        CloudPlayer player = this.connection.getPlayer();

        StartGamePacket packet = startGame(CloudPlayerInitializationPackets.create(player));

        assertEquals(player.getUniqueId(), packet.getUniqueEntityId());
        assertEquals(player.getRuntimeId(), packet.getRuntimeEntityId());
        assertEquals(player.getPosition(), packet.getPlayerPosition());
        assertEquals(player.getLevel().getDimension(), packet.getDimensionId());
        assertEquals(player.getLevel().getName(), packet.getLevelName());
        assertEquals(player.getLevel().getSpawnLocation().toInt(), packet.getDefaultSpawn());
        assertEquals(player.getAbilities().playerPermission(), packet.getDefaultPlayerPermission());
        assertTrue(packet.isBlockNetworkIdsHashed());
        assertTrue(packet.isInventoriesServerAuthoritative());
    }

    @Test
    void spectatorModeIsAppliedAfterWorldDefinitions() {
        CloudPlayer player = this.connection.getPlayer();
        player.setGameMode(GameMode.SPECTATOR);

        List<BedrockPacket> packets = CloudPlayerInitializationPackets.create(player);

        assertEquals(GameType.SURVIVAL, startGame(packets).getPlayerGameType());
        SetPlayerGameTypePacket gameMode = assertInstanceOf(SetPlayerGameTypePacket.class, packets.getLast());
        assertEquals(GameModeNetworkMapping.playerTypeId(GameMode.SPECTATOR), gameMode.getGamemode());
        assertEquals(BedrockPacketType.AVAILABLE_ENTITY_IDENTIFIERS,
                packets.get(packets.size() - 2).getPacketType());
    }

    @Test
    void nonSpectatorsStartWithTheirSelectedGameMode() {
        CloudPlayer player = this.connection.getPlayer();
        player.setGameMode(GameMode.ADVENTURE);

        List<BedrockPacket> packets = CloudPlayerInitializationPackets.create(player);

        assertEquals(GameType.ADVENTURE, startGame(packets).getPlayerGameType());
        assertFalse(packets.stream().anyMatch(SetPlayerGameTypePacket.class::isInstance));
    }

    @Test
    void startingAnOnlinePlayerAgainDoesNotResendInitialization() {
        CloudPlayer player = this.connection.getPlayer();
        this.sentPackets.clear();

        assertThrows(IllegalStateException.class, () -> player.startGame(player.getLocation()));

        assertTrue(this.sentPackets.isEmpty());
        assertTrue(player.isOnline());
    }

    private static StartGamePacket startGame(List<BedrockPacket> packets) {
        return packets.stream().filter(StartGamePacket.class::isInstance)
                .map(StartGamePacket.class::cast).findFirst().orElseThrow();
    }
}
