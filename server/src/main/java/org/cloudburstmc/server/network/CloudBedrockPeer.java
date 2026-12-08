package org.cloudburstmc.server.network;

import io.netty.channel.Channel;
import io.netty.channel.EventLoop;
import io.netty.util.AttributeKey;
import io.netty.util.concurrent.ScheduledFuture;
import io.netty.util.internal.SystemPropertyUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.translation.GlobalTranslator;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.protocol.adventure.BedrockComponent;
import org.cloudburstmc.protocol.bedrock.BedrockPeer;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.BedrockSessionFactory;
import org.cloudburstmc.protocol.bedrock.data.DisconnectFailReason;
import org.cloudburstmc.protocol.bedrock.netty.BedrockPacketWrapper;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketHandler;
import org.cloudburstmc.protocol.bedrock.packet.DisconnectPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubClientLoginPacket;
import org.cloudburstmc.protocol.bedrock.packet.UnknownPacket;

import javax.crypto.SecretKey;
import java.security.PublicKey;
import java.util.Locale;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public abstract class CloudBedrockPeer extends BedrockPeer {

    private static final int DISCONNECT_TIMEOUT_SECONDS = SystemPropertyUtil.getInt("org.cloudburstmc.protocol.bedrock.disconnectTimeout", 10);
    private static final AttributeKey<Boolean> DISCONNECT_PENDING = AttributeKey.valueOf(CloudBedrockPeer.class, "disconnectPending");

    private final GameplayPacketQueue gameplayPackets = new GameplayPacketQueue();
    private @Nullable ScheduledFuture<?> disconnectDeadline;
    private boolean gameplay;

    protected CloudBedrockPeer(Channel channel, BedrockSessionFactory sessionFactory) {
        super(channel, sessionFactory);
    }

    public abstract long getPing();

    public boolean requiresAuthenticatedLogin() {
        return false;
    }

    @Override
    public void enableEncryption(@NonNull SecretKey secretKey) {
        throw new UnsupportedOperationException("The transport handles encryption");
    }

    /**
     * @return the reason for rejecting the login identity, or null if the transport does not reject it
     */
    public abstract @Nullable String loginIdentityMismatch(PublicKey loginKey, @Nullable String loginXuid, boolean authenticatedTransport);

    /**
     * Returns the gameplay queue before the connection switches out of login.
     */
    @SuppressWarnings("resource")
    public GameplayPacketQueue startGameplay(BedrockServerSession session, BedrockPacketHandler disconnectHandler, PacketLimiter limiter) {
        if (session.getPeer() != this || session.isSubClient()) {
            throw new IllegalStateException("Only the primary session can start gameplay");
        }

        this.gameplayPackets.limit(limiter);

        this.getChannel().eventLoop().execute(() -> {
            if (!this.getChannel().isActive() || !session.isConnected()) {
                disconnectHandler.onDisconnect("Connection closed before gameplay");
                return;
            }

            session.setPacketHandler(disconnectHandler);
            this.gameplay = true;
        });
        return this.gameplayPackets;
    }

    @Override
    protected void onBedrockPacket(BedrockPacketWrapper wrapper) {
        if (wrapper.getSenderSubClientId() != 0 || wrapper.getTargetSubClientId() != 0
                || wrapper.getPacket() instanceof SubClientLoginPacket || wrapper.getPacket() instanceof UnknownPacket) {
            return;
        }

        if (!this.gameplay) {
            super.onBedrockPacket(wrapper);
        } else if (this.getChannel().isActive() && !this.gameplayPackets.offer(wrapper.getPacket(), wrapper.getPacketBuffer().readableBytes())) {
            this.gameplayPackets.close();
            this.getChannel().close();
        }
    }

    /**
     * Sends the first disconnect reason and gives the client time to close the connection.
     */
    public void disconnectSession(BedrockServerSession session, DisconnectFailReason reason, Component message, Locale locale) {
        if (session.getPeer() != this || session.isSubClient()) {
            throw new IllegalArgumentException("Only this peer's primary session controls the connection");
        }

        Channel channel = this.getChannel();
        if (!channel.isOpen() || channel.attr(DISCONNECT_PENDING).setIfAbsent(true) != null) {
            return;
        }

        EventLoop loop = channel.eventLoop();
        if (loop.inEventLoop()) {
            this.beginDisconnect(session, reason, message, locale);
            return;
        }

        try {
            loop.execute(() -> this.beginDisconnect(session, reason, message, locale));
        } catch (RejectedExecutionException rejected) {
            channel.close();
        }
    }

    public static boolean hasPendingDisconnect(Channel channel) {
        return channel.isOpen() && channel.hasAttr(DISCONNECT_PENDING) && Boolean.TRUE.equals(channel.attr(DISCONNECT_PENDING).get());
    }

    @SuppressWarnings("resource")
    private void beginDisconnect(BedrockServerSession session, DisconnectFailReason reason, Component message, Locale locale) {
        if (!session.isConnected()) {
            return;
        }

        Channel channel = this.getChannel();
        if (channel.pipeline().get(CloudLoginTimeoutHandler.class) != null) {
            channel.pipeline().remove(CloudLoginTimeoutHandler.class);
        }
        this.blackholeInboundPackets();

        BedrockComponent kickMessage = new BedrockComponent(GlobalTranslator.render(message, locale));
        DisconnectPacket packet = new DisconnectPacket();
        packet.setReason(reason);
        packet.setKickMessage(kickMessage);
        this.disconnectDeadline = channel.eventLoop().schedule(() -> {
            if (session.isConnected()) {
                session.close(kickMessage);
            }
        }, DISCONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        session.sendPacketImmediately(packet);
    }

    @Override
    protected void onClose() {
        if (!this.getChannel().isOpen()) {
            if (this.disconnectDeadline != null) {
                this.disconnectDeadline.cancel(false);
                this.disconnectDeadline = null;
            }
            this.gameplayPackets.close();
        }
        super.onClose();
    }
}
