package org.cloudburstmc.server.network.forwarding;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.DefaultEventLoopGroup;
import org.cloudburstmc.api.network.ForwardedPlayerConnection;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketHandler;
import org.cloudburstmc.protocol.bedrock.packet.PlayStatusPacket;
import org.cloudburstmc.protocol.bedrock.packet.RequestNetworkSettingsPacket;
import org.cloudburstmc.protocol.common.PacketSignal;
import org.cloudburstmc.protocol.common.util.VarInts;
import org.cloudburstmc.server.network.ProtocolInfo;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CloudForwardedPlayerConnectionTest {

    @Test
    void exchangesUnbatchedPacketsOnTheForwardedPlayerSession() throws Exception {
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 19132);
        BedrockCodec codec = ProtocolInfo.getDefaultPacketCodec();
        CompletableFuture<BedrockServerSession> session = new CompletableFuture<>();
        CompletableFuture<RequestNetworkSettingsPacket> received = new CompletableFuture<>();
        CompletableFuture<byte[]> sent = new CompletableFuture<>();
        DefaultEventLoopGroup eventLoops = new DefaultEventLoopGroup(1);
        CloudForwardedPlayerInitializer initializer = new CloudForwardedPlayerInitializer(codec, 10,
                connection -> true, created -> {
                    created.setPacketHandler(new BedrockPacketHandler() {
                        @Override
                        public PacketSignal handle(RequestNetworkSettingsPacket packet) {
                            received.complete(packet);
                            return PacketSignal.HANDLED;
                        }
                    });
                    session.complete(created);
                });

        try {
            ForwardedPlayerConnection connection = CloudForwardedPlayerConnection.open(eventLoops, address, sent::complete, initializer)
                    .toCompletableFuture().get(5, TimeUnit.SECONDS);
            try (connection) {
                BedrockServerSession playerSession = session.get(5, TimeUnit.SECONDS);
                assertEquals(address, playerSession.getSocketAddress());
                assertTrue(assertInstanceOf(CloudForwardedPlayerPeer.class, playerSession.getPeer()).requiresAuthenticatedLogin());

                ByteBuf inbound = Unpooled.buffer();
                try {
                    VarInts.writeUnsignedInt(inbound, codec.getPacketDefinition(RequestNetworkSettingsPacket.class).getId());
                    inbound.writeInt(codec.getProtocolVersion());
                    assertTrue(connection.receive(ByteBufUtil.getBytes(inbound)));
                } finally {
                    inbound.release();
                }
                assertEquals(codec.getProtocolVersion(), received.get(5, TimeUnit.SECONDS).getProtocolVersion());

                PlayStatusPacket status = new PlayStatusPacket();
                status.setStatus(PlayStatusPacket.Status.LOGIN_SUCCESS);
                playerSession.sendPacketImmediately(status);
                ByteBuf outbound = Unpooled.wrappedBuffer(sent.get(5, TimeUnit.SECONDS));
                try {
                    assertEquals(codec.getPacketDefinition(PlayStatusPacket.class).getId(), VarInts.readUnsignedInt(outbound));
                    assertEquals(PlayStatusPacket.Status.LOGIN_SUCCESS.ordinal(), outbound.readInt());
                    assertFalse(outbound.isReadable());
                } finally {
                    outbound.release();
                }
            }
            connection.closed().toCompletableFuture().get(5, TimeUnit.SECONDS);
            assertFalse(connection.receive(new byte[]{0}));
        } finally {
            eventLoops.shutdownGracefully(0, 1, TimeUnit.SECONDS).syncUninterruptibly();
        }
    }

    @Test
    void rejectedChannelDoesNotCreateASession() {
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 19132);
        CompletableFuture<BedrockServerSession> session = new CompletableFuture<>();
        DefaultEventLoopGroup eventLoops = new DefaultEventLoopGroup(1);
        CloudForwardedPlayerInitializer initializer = new CloudForwardedPlayerInitializer(
                ProtocolInfo.getDefaultPacketCodec(), 10, connection -> false, session::complete);

        try {
            CompletionStage<ForwardedPlayerConnection> ready =
                    CloudForwardedPlayerConnection.open(eventLoops, address, packet -> fail(), initializer);
            assertThrows(ExecutionException.class, () -> ready.toCompletableFuture().get(5, TimeUnit.SECONDS));
            assertFalse(session.isDone());
        } finally {
            eventLoops.shutdownGracefully(0, 1, TimeUnit.SECONDS).syncUninterruptibly();
        }
    }
}
