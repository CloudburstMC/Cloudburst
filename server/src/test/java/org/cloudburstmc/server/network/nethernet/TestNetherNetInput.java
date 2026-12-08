package org.cloudburstmc.server.network.nethernet;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.netty.BedrockPacketWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;

/**
 * Hands packets to a session as if its client had sent them.
 */
@UtilityClass
public class TestNetherNetInput {

    /**
     * Delivers a packet from the client of the session.
     *
     * @param session the session
     * @param packet  the packet the client sent
     */
    public static void receive(BedrockServerSession session, BedrockPacket packet) {
        ByteBuf buffer = Unpooled.wrappedBuffer(new byte[1]);
        session.getPeer().getChannel().pipeline().context(BedrockPacketCodec.NAME)
                .fireChannelRead(BedrockPacketWrapper.create(0, 0, 0, packet, buffer));
    }
}
