package org.cloudburstmc.server.network.nethernet;

import io.netty.channel.Channel;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannel;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChildChannel;
import org.cloudburstmc.netty.util.nethernet.PlayerInfo;
import org.cloudburstmc.netty.util.nethernet.TransportIdentityBinding;
import org.cloudburstmc.protocol.bedrock.BedrockSessionFactory;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.*;
import org.cloudburstmc.protocol.common.util.Zlib;
import org.cloudburstmc.server.network.CloudBedrockPeer;
import org.cloudburstmc.server.network.ThresholdCompressionStrategy;

import java.security.PublicKey;
import java.util.Objects;

public class CloudNetherNetPeer extends CloudBedrockPeer {

    private static final CompressionStrategy ZLIB = new SimpleCompressionStrategy(new ZlibCompression(Zlib.RAW));
    private static final CompressionStrategy SNAPPY = new SimpleCompressionStrategy(new SnappyCompression());
    private static final CompressionStrategy NONE = new SimpleCompressionStrategy(new NoopCompression());

    public CloudNetherNetPeer(Channel channel, BedrockSessionFactory sessionFactory) {
        super(channel, sessionFactory);
    }

    @Override
    public long getPing() {
        return ((NetherNetChannel) this.getChannel()).getPing();
    }

    @Override
    public void setCompression(PacketCompressionAlgorithm algorithm) {
        this.setCompression(algorithm, 0);
    }

    public void setCompression(PacketCompressionAlgorithm algorithm, int threshold) {
        CompressionStrategy strategy = switch (Objects.requireNonNull(algorithm, "algorithm")) {
            case ZLIB -> ZLIB;
            case SNAPPY -> SNAPPY;
            case NONE -> NONE;
        };

        super.setCompression(new ThresholdCompressionStrategy(strategy, threshold));
    }

    @Override
    public @Nullable String loginIdentityMismatch(PublicKey loginKey, @Nullable String loginXuid, boolean authenticatedTransport) {
        String mismatch = TransportIdentityBinding.mismatch(this.getChannel(), loginKey);
        if (mismatch != null || !authenticatedTransport) {
            return mismatch;
        }

        PlayerInfo player = this.getChannel().attr(NetherNetChildChannel.PLAYER_INFO).get();
        return player == null || loginXuid == null || loginXuid.isBlank() || !loginXuid.equals(player.xuid()) ? "the transport and login XUIDs do not match" : null;
    }
}
