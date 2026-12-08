package org.cloudburstmc.server.network.forwarding;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.handler.codec.MessageToMessageEncoder;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.protocol.adventure.AdventureTextConverter;
import org.cloudburstmc.protocol.bedrock.BedrockPeer;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.PacketDirection;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.netty.BedrockPacketWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec_v3;
import org.cloudburstmc.server.network.CloudLoginTimeoutHandler;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

@Log4j2
@RequiredArgsConstructor
public class CloudForwardedPlayerInitializer extends ChannelInitializer<Channel> {

    @NonNull
    private final BedrockCodec codec;
    private final int loginTimeoutSeconds;
    @NonNull
    private final Predicate<Channel> admit;
    @NonNull
    private final Consumer<BedrockServerSession> initializeSession;

    @Override
    protected void initChannel(Channel channel) {
        channel.attr(PacketDirection.ATTRIBUTE).set(PacketDirection.CLIENT_BOUND);

        BedrockPacketCodec packetCodec = new BedrockPacketCodec_v3();
        packetCodec.setCodec(this.codec);
        packetCodec.getHelper().setTextConverter(new AdventureTextConverter());

        channel.pipeline()
                .addLast(new ChannelInboundHandlerAdapter() {
                    @Override
                    public void channelActive(ChannelHandlerContext context) {
                        if (CloudForwardedPlayerInitializer.this.admit.test(context.channel())) {
                            context.fireChannelActive();
                        } else {
                            context.close();
                        }
                    }
                })
                .addLast(new CloudLoginTimeoutHandler(this.loginTimeoutSeconds))
                .addLast(new MessageToMessageEncoder<BedrockPacketWrapper>() {
                    @Override
                    protected void encode(ChannelHandlerContext context, BedrockPacketWrapper packet, List<Object> output) {
                        output.add(packet.getPacketBuffer().retainedSlice());
                    }
                })
                .addLast(BedrockPacketCodec.NAME, packetCodec)
                .addLast(BedrockPeer.NAME, new CloudForwardedPlayerPeer(channel, this::createSession))
                .addLast(new ChannelInboundHandlerAdapter() {
                    @Override
                    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
                        log.debug("Closing forwarded connection {} after {}", context.channel().remoteAddress(),
                                cause.getClass().getSimpleName());
                        context.close();
                    }
                });
    }

    private BedrockServerSession createSession(BedrockPeer peer, int subClientId) {
        BedrockServerSession session = new BedrockServerSession(peer, subClientId);
        this.initializeSession.accept(session);
        return session;
    }
}
