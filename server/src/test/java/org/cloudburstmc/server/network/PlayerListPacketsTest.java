package org.cloudburstmc.server.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.cloudburstmc.protocol.bedrock.data.BuildPlatform;
import org.cloudburstmc.protocol.bedrock.data.skin.ImageData;
import org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.packet.PlayerListPacket;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

class PlayerListPacketsTest {

    private static final UUID SELF = new UUID(0, 1);
    private static final UUID VISIBLE = new UUID(0, 2);
    private static final UUID HIDDEN = new UUID(0, 3);

    @Test
    void fullRosterRetainsSelfAndVisibleEntriesInEncounterOrder() {
        List<UUID> described = new ArrayList<>();
        List<UUID> online = List.of(VISIBLE, HIDDEN, SELF);
        PlayerListPacket packet = PlayerListPackets.snapshot(online, id -> !id.equals(HIDDEN), id -> {
            described.add(id);
            return profile(id);
        });
        assertEquals(List.of(VISIBLE, SELF), packet.getEntries().stream().map(PlayerListPacket.Entry::getUuid).toList());
        assertEquals(List.of(VISIBLE, SELF), described);
        assertEquals(online, List.of(VISIBLE, HIDDEN, SELF));
    }

    @Test
    void additionsPreserveAllEntryMetadataAndUseFreshPackets() {
        PlayerListPackets.Profile first = profile(SELF);
        PlayerListPackets.Profile second = profile(VISIBLE);
        PlayerListPacket packet = PlayerListPackets.additions(List.of(first, second));
        assertEquals(2, packet.getEntries().size());
        for (int index = 0; index < 2; index++) {
            PlayerListPackets.Profile expected = index == 0 ? first : second;
            PlayerListPacket.Entry entry = packet.getEntries().get(index);
            assertEquals(PlayerListPacket.Action.ADD, entry.getAction());
            assertEquals(expected.serverId(), entry.getUuid());
            assertEquals(expected.entityId(), entry.getEntityId());
            assertEquals(expected.name(), entry.getName());
            assertEquals(expected.xuid(), entry.getXuid());
            assertSame(expected.skin(), entry.getSkin());
            assertEquals(expected.skin().getColor(), entry.getColor());
            assertEquals("", entry.getPlatformChatId());
            assertEquals(BuildPlatform.UNKNOWN, entry.getBuildPlatform());
            assertFalse(entry.isHost());
            assertFalse(entry.isTeacher());
            assertFalse(entry.isSubClient());
        }

        packet.getEntries().clear();
        assertEquals(1, PlayerListPackets.additions(List.of(first)).getEntries().size());
        assertTrue(PlayerListPackets.additions(List.of()).getEntries().isEmpty());
    }

    @Test
    void additionsPreserveSkinTrustOnTheWire() {
        BedrockCodec codec = ProtocolInfo.getDefaultPacketCodec();
        BedrockCodecHelper helper = codec.createHelper();
        int packetId = requireNonNull(codec.getPacketDefinition(PlayerListPacket.class)).getId();
        PlayerListPacket outgoing = PlayerListPackets.additions(List.of(profile(SELF), profile(VISIBLE)));
        ByteBuf buffer = Unpooled.buffer();

        try {
            codec.tryEncode(helper, buffer, outgoing);
            PlayerListPacket incoming = assertInstanceOf(
                    PlayerListPacket.class, codec.tryDecode(helper, buffer, packetId));

            assertEquals(2, incoming.getEntries().size());
            assertTrue(incoming.getEntries().getFirst().getSkin().isTrusted());
            assertFalse(incoming.getEntries().getLast().getSkin().isTrusted());
        } finally {
            buffer.release();
        }
    }

    @Test
    void collectionAudienceExcludesSubjectBeforeApplyingVisibility() {
        record Viewer(UUID id, boolean visible) { }
        Viewer self = new Viewer(SELF, true);
        Viewer visible = new Viewer(VISIBLE, true);
        Viewer hidden = new Viewer(HIDDEN, false);
        List<Viewer> candidates = List.of(self, hidden, visible, visible);
        List<UUID> visibilityQueries = new ArrayList<>();
        List<Viewer> selected = PlayerListPackets.incrementalViewers(candidates, SELF, Viewer::id, viewer -> {
            visibilityQueries.add(viewer.id());
            return viewer.visible();
        });
        assertEquals(List.of(visible, visible), selected);
        assertEquals(List.of(HIDDEN, VISIBLE, VISIBLE), visibilityQueries);
        assertEquals(List.of(self, hidden, visible, visible), candidates);
        assertEquals(List.of(self, visible, visible), PlayerListPackets.viewers(candidates, Viewer::visible));
    }

    @Test
    void removalsContainOnlyTheRequestedIdentity() {
        PlayerListPacket removal = PlayerListPackets.removal(HIDDEN);
        assertEquals(1, removal.getEntries().size());
        PlayerListPacket.Entry entry = removal.getEntries().getFirst();
        assertEquals(HIDDEN, entry.getUuid());
        assertEquals(PlayerListPacket.Action.REMOVE, entry.getAction());
        assertNull(entry.getSkin());
    }

    private static PlayerListPackets.Profile profile(UUID id) {
        SerializedSkin skin = SerializedSkin.builder()
                .skinId("skin-" + id)
                .geometryName("geometry.humanoid.custom")
                .skinData(ImageData.of(64, 64, new byte[SerializedSkin.DOUBLE_SKIN_SIZE]))
                .geometryData("")
                .color(new Color(20, 40, 60, 80))
                .trusted(id.equals(SELF))
                .build();
        return new PlayerListPackets.Profile(id, id.getLeastSignificantBits() + 50,
                "§aPlayer-" + id.getLeastSignificantBits(), skin, "xuid-" + id.getLeastSignificantBits());
    }
}
