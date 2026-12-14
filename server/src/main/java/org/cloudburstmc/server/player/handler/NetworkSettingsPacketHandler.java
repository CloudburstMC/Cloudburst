package org.cloudburstmc.server.player.handler;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.protocol.adventure.AdventureTextConverter;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.compat.BedrockCompat;
import org.cloudburstmc.protocol.bedrock.data.DisconnectFailReason;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.protocol.common.PacketSignal;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.locale.LocaleManager;
import org.cloudburstmc.server.network.CloudBedrockPeer;
import org.cloudburstmc.server.network.ProtocolInfo;
import org.cloudburstmc.server.network.nethernet.CloudNetherNetPeer;

import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@RequiredArgsConstructor(access = AccessLevel.PUBLIC)
public class NetworkSettingsPacketHandler implements BedrockPacketHandler {

    private final BedrockServerSession session;
    private final CloudServer server;
    private final boolean authenticatedTransport;

    @Override
    public PacketSignal handlePacket(BedrockPacket packet) {
        if (CloudBedrockPeer.hasPendingDisconnect(this.session.getPeer().getChannel())) {
            return PacketSignal.HANDLED;
        }

        return BedrockPacketHandler.super.handlePacket(packet);
    }

    @Override
    public PacketSignal handle(RequestNetworkSettingsPacket packet) {
        int protocolVersion = packet.getProtocolVersion();
        BedrockCodec codec = ProtocolInfo.getPacketCodec(protocolVersion);
        if (codec == null) {
            this.rejectVersion(protocolVersion);
            return PacketSignal.HANDLED;
        }

        this.session.setCodec(codec);
        this.session.getPeer().getCodecHelper().setTextConverter(new AdventureTextConverter());

        int threshold = this.server.getConfig().getNetworkCompressionThreshold();
        PacketCompressionAlgorithm algorithm = switch (this.server.getConfig().getNetwork().getCompressionAlgorithm()) {
            case ZLIB -> PacketCompressionAlgorithm.ZLIB;
            case SNAPPY -> PacketCompressionAlgorithm.SNAPPY;
        };

        NetworkSettingsPacket networkSettings = new NetworkSettingsPacket();
        networkSettings.setCompressionThreshold(threshold);
        networkSettings.setCompressionAlgorithm(algorithm);
        this.session.sendPacketImmediately(networkSettings);
        ((CloudNetherNetPeer) this.session.getPeer()).setCompression(algorithm, threshold);
        this.session.setPacketHandler(new LoginPacketHandler(this.session, this.server, this.authenticatedTransport));
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(LoginPacket packet) {
        int protocolVersion = packet.getProtocolVersion();

        if (ProtocolInfo.getPacketCodec(protocolVersion) == null) {
            this.rejectVersion(protocolVersion);
        } else {
            this.disconnect(
                    protocolVersion,
                    DisconnectFailReason.LOGIN_PACKET_NO_REQUEST,
                    "cloudburst.disconnect.invalidPacket"
            );
        }

        return PacketSignal.HANDLED;
    }

    private void rejectVersion(int protocolVersion) {
        this.server.getNetwork().reportExternalRejection(this.session.getPeer().getChannel(), "unsupported_version");

        DisconnectFailReason reason;
        String messageKey;

        if (protocolVersion < ProtocolInfo.getDefaultProtocolVersion()) {
            reason = DisconnectFailReason.OUTDATED_CLIENT;
            messageKey = "cloudburst.disconnect.outdatedClient";
        } else {
            reason = DisconnectFailReason.OUTDATED_SERVER;
            messageKey = "cloudburst.disconnect.outdatedServer";
        }

        String supported = ProtocolInfo.getPacketCodecs().stream()
                .map(BedrockCodec::getMinecraftVersion)
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));

        this.disconnect(protocolVersion, reason, messageKey, supported);
    }

    private void disconnect(int protocolVersion, DisconnectFailReason reason, String key, Object... arguments) {
        CloudBedrockPeer peer = (CloudBedrockPeer) this.session.getPeer();
        if (CloudBedrockPeer.hasPendingDisconnect(peer.getChannel())) {
            return;
        }

        // DisconnectPacket changed in older protocols. Do not encode it with the default codec.
        this.session.setCodec(BedrockCompat.disconnectCompat(protocolVersion));
        peer.getCodecHelper().setTextConverter(new AdventureTextConverter());

        // Login has not supplied a client locale yet. Render using the server language before sending.
        LocaleManager language = this.server.getLanguage();
        Locale locale = Objects.requireNonNullElse(language.getLocale(), LocaleManager.FALLBACK_LOCALE);
        Component message = Component.text(language.translate(key, arguments));

        peer.disconnectSession(this.session, reason, message, locale);
    }
}
