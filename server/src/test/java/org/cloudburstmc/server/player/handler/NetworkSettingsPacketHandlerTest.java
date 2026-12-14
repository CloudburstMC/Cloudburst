package org.cloudburstmc.server.player.handler;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.kyori.adventure.text.TextComponent;
import org.cloudburstmc.protocol.adventure.BedrockComponent;
import org.cloudburstmc.protocol.bedrock.BedrockPeer;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockPacketSerializer;
import org.cloudburstmc.protocol.bedrock.codec.compat.BedrockCompat;
import org.cloudburstmc.protocol.bedrock.codec.v291.serializer.DisconnectSerializer_v291;
import org.cloudburstmc.protocol.bedrock.codec.v622.serializer.DisconnectSerializer_v622;
import org.cloudburstmc.protocol.bedrock.codec.v712.serializer.DisconnectSerializer_v712;
import org.cloudburstmc.protocol.bedrock.data.DisconnectFailReason;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.CompressionCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.NoopCompression;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.SimpleCompressionStrategy;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec_v3;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.locale.LocaleManager;
import org.cloudburstmc.server.network.CloudBedrockPeer;
import org.cloudburstmc.server.network.CloudLoginTimeoutHandler;
import org.cloudburstmc.server.network.CloudNetwork;
import org.cloudburstmc.server.network.ProtocolInfo;
import org.cloudburstmc.server.network.nethernet.CloudNetherNetPeer;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class NetworkSettingsPacketHandlerTest {

    private static LocaleManager language;
    private static Field networkField;
    private static CloudNetwork previousNetwork;
    private static CloudNetwork testNetwork;

    @BeforeAll
    static void setUpServer() throws ReflectiveOperationException {
        CloudServer server = HeadlessServer.get();
        language = server.getLanguage();

        // The headless fixture omits the network. Attach an unbound instance without opening sockets.
        networkField = CloudServer.class.getDeclaredField("network");
        networkField.setAccessible(true);
        previousNetwork = (CloudNetwork) networkField.get(server);

        if (previousNetwork == null) {
            testNetwork = new CloudNetwork(server);
            networkField.set(server, testNetwork);
        }
    }

    @AfterAll
    static void restoreServer() throws IllegalAccessException {
        if (testNetwork != null) {
            networkField.set(HeadlessServer.get(), previousNetwork);
            testNetwork.close();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {291, 527, 621, 622, 649, 711, 712, 975, 2258})
    void olderClientsReceiveAReadableDisconnectInTheirPacketFormat(int protocol) {
        try (Connection connection = new Connection()) {
            RequestNetworkSettingsPacket request = new RequestNetworkSettingsPacket();
            request.setProtocolVersion(protocol);
            connection.handler.handlePacket(request);
            connection.channel.runPendingTasks();

            DisconnectPacket packet = connection.disconnect();
            assertEquals(DisconnectFailReason.OUTDATED_CLIENT, packet.getReason());
            String expected = language.translate("cloudburst.disconnect.outdatedClient", ProtocolInfo.getDefaultMinecraftVersion());
            assertEquals(expected, text(packet.getKickMessage(CharSequence.class)));
            assertTrue(expected.contains(ProtocolInfo.getDefaultMinecraftVersion()));
            assertFalse(expected.contains("cloudburst.disconnect"));
            assertSame(BedrockCompat.disconnectCompat(protocol), connection.session.getCodec());

            // Decode with the historical layout, independently of the serializer chosen by the server.
            BedrockPacketSerializer<DisconnectPacket> decoder = clientDisconnectSerializer(protocol);
            ByteBuf bytes = Unpooled.buffer();
            try {
                connection.session.getCodec().tryEncode(connection.peer.getCodecHelper(), bytes, packet);
                DisconnectPacket decoded = new DisconnectPacket();
                decoder.deserialize(bytes, connection.peer.getCodecHelper(), decoded);
                assertFalse(decoded.isMessageSkipped());
                assertEquals(expected, text(decoded.getKickMessage(CharSequence.class)));
                assertFalse(bytes.isReadable(), "Unexpected bytes in legacy disconnect");
            } finally {
                bytes.release();
            }
            assertTrue(CloudBedrockPeer.hasPendingDisconnect(connection.channel));
        }
    }

    @Test
    void newerClientsReceiveTheServerOutdatedReason() {
        try (Connection connection = new Connection()) {
            connection.request(ProtocolInfo.getDefaultProtocolVersion() + 1);
            DisconnectPacket packet = connection.disconnect();
            assertEquals(DisconnectFailReason.OUTDATED_SERVER, packet.getReason());
            assertEquals(language.translate("cloudburst.disconnect.outdatedServer", ProtocolInfo.getDefaultMinecraftVersion()),
                    text(packet.getKickMessage(CharSequence.class)));
        }
    }

    @Test
    void oldClientsThatSendLoginFirstAreRejectedWithoutWaitingForTimeout() {
        try (Connection connection = new Connection()) {
            LoginPacket login = new LoginPacket();
            login.setProtocolVersion(471);
            connection.handler.handlePacket(login);
            connection.channel.runPendingTasks();
            assertEquals(DisconnectFailReason.OUTDATED_CLIENT, connection.disconnect().getReason());
        }
    }

    @Test
    void theFirstDisconnectWinsAndLaterRejectionsCannotChangeItsCodec() {
        try (Connection connection = new Connection()) {
            connection.request(527);
            connection.request(2258);
            assertEquals(1, connection.session.packets.size());
            assertSame(BedrockCompat.CODEC_v291, connection.session.getCodec());
        }
    }

    @Test
    void rejectionCancelsTheLoginTimeoutAndKeepsTheMessageVisibleForTheDisconnectGracePeriod() {
        try (Connection connection = new Connection()) {
            CloudLoginTimeoutHandler timeout = new CloudLoginTimeoutHandler(1);
            connection.channel.pipeline().addLast(timeout);
            connection.channel.pipeline().fireChannelActive();
            connection.channel.advanceTimeBy(900, TimeUnit.MILLISECONDS);

            connection.request(527);
            assertNull(connection.channel.pipeline().get(CloudLoginTimeoutHandler.class));

            connection.channel.advanceTimeBy(100, TimeUnit.MILLISECONDS);
            connection.channel.runScheduledPendingTasks();
            assertTrue(connection.channel.isOpen());
            assertNull(connection.session.closeReason);
            int gracePeriod = Integer.getInteger("org.cloudburstmc.protocol.bedrock.disconnectTimeout", 10);
            connection.channel.advanceTimeBy(gracePeriod, TimeUnit.SECONDS);
            connection.channel.runScheduledPendingTasks();

            String expected = text(connection.disconnect().getKickMessage(CharSequence.class));
            assertEquals(expected, text(connection.session.closeReason));
        }
    }

    @Test
    void supportedClientsStillNegotiateNetworkSettingsAndProceedToLogin() {
        try (Connection connection = new Connection()) {
            connection.request(ProtocolInfo.getDefaultProtocolVersion());
            assertEquals(1, connection.session.packets.size());
            assertInstanceOf(NetworkSettingsPacket.class, connection.session.packets.getFirst());
            assertSame(ProtocolInfo.getDefaultPacketCodec(), connection.session.getCodec());
            assertInstanceOf(LoginPacketHandler.class, connection.session.getPacketHandler());
            assertFalse(CloudBedrockPeer.hasPendingDisconnect(connection.channel));
        }
    }

    @Test
    void supportedClientsCannotSkipNetworkSettingsNegotiation() {
        try (Connection connection = new Connection()) {
            LoginPacket login = new LoginPacket();
            login.setProtocolVersion(ProtocolInfo.getDefaultProtocolVersion());
            connection.handler.handlePacket(login);
            connection.channel.runPendingTasks();
            assertEquals(DisconnectFailReason.LOGIN_PACKET_NO_REQUEST, connection.disconnect().getReason());
            assertEquals(language.translate("cloudburst.disconnect.invalidPacket"),
                    text(connection.disconnect().getKickMessage(CharSequence.class)));
        }
    }

    @Test
    void queuedPacketsCannotResumeLoginAfterRejection() {
        try (Connection connection = new Connection()) {
            connection.request(527);
            connection.request(ProtocolInfo.getDefaultProtocolVersion());

            assertEquals(1, connection.session.packets.size());
            assertSame(BedrockCompat.CODEC_v291, connection.session.getCodec());
            assertNull(connection.session.getPacketHandler());
        }
    }

    private static String text(CharSequence value) {
        BedrockComponent wrapper = assertInstanceOf(BedrockComponent.class, value);
        TextComponent component = assertInstanceOf(TextComponent.class, wrapper.asComponent());
        return component.content();
    }

    private static BedrockPacketSerializer<DisconnectPacket> clientDisconnectSerializer(int protocol) {
        if (protocol < 622) {
            return DisconnectSerializer_v291.INSTANCE;
        }

        if (protocol < 712) {
            return DisconnectSerializer_v622.INSTANCE;
        }

        return DisconnectSerializer_v712.INSTANCE;
    }

    private static final class Connection implements AutoCloseable {

        private final EmbeddedChannel channel = newChannel();
        private final CloudNetherNetPeer peer = new CloudNetherNetPeer(this.channel, BedrockServerSession::new);
        private final RecordingSession session = new RecordingSession(this.peer);
        private final NetworkSettingsPacketHandler handler = new NetworkSettingsPacketHandler(
                this.session, HeadlessServer.get(), false);

        private Connection() {
            this.channel.freezeTime();
            this.peer.setCodec(BedrockCompat.CODEC);
        }

        private void request(int protocolVersion) {
            RequestNetworkSettingsPacket request = new RequestNetworkSettingsPacket();
            request.setProtocolVersion(protocolVersion);
            this.handler.handlePacket(request);
            this.channel.runPendingTasks();
        }

        private static EmbeddedChannel newChannel() {
            EmbeddedChannel channel = new EmbeddedChannel();
            SimpleCompressionStrategy strategy = new SimpleCompressionStrategy(new NoopCompression());
            CompressionCodec compression = new CompressionCodec(strategy, false);

            channel.pipeline()
                    .addLast(CompressionCodec.NAME, compression)
                    .addLast(BedrockPacketCodec.NAME, new BedrockPacketCodec_v3());

            return channel;
        }

        private DisconnectPacket disconnect() {
            assertEquals(1, this.session.packets.size());
            return assertInstanceOf(DisconnectPacket.class, this.session.packets.getFirst());
        }

        @Override
        public void close() {
            this.channel.finishAndReleaseAll();
        }
    }

    private static final class RecordingSession extends BedrockServerSession {

        private final List<BedrockPacket> packets = new ArrayList<>();
        private CharSequence closeReason;

        private RecordingSession(BedrockPeer peer) {
            super(peer, 0);
        }

        @Override
        public void sendPacketImmediately(BedrockPacket packet) {
            this.packets.add(packet);
        }

        @Override
        public void close(CharSequence reason) {
            this.closeReason = reason;
        }
    }
}
