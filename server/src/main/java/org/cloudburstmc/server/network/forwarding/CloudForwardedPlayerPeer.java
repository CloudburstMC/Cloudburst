package org.cloudburstmc.server.network.forwarding;

import io.netty.channel.Channel;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.protocol.bedrock.BedrockSessionFactory;
import org.cloudburstmc.server.network.CloudBedrockPeer;

import java.security.PublicKey;

public class CloudForwardedPlayerPeer extends CloudBedrockPeer {

    public CloudForwardedPlayerPeer(Channel channel, BedrockSessionFactory sessionFactory) {
        super(channel, sessionFactory);
    }

    @Override
    public boolean requiresAuthenticatedLogin() {
        return true;
    }

    @Override
    public @Nullable String loginIdentityMismatch(PublicKey loginKey, @Nullable String loginXuid, boolean authenticatedTransport) {
        return null;
    }

    @Override
    public long getPing() {
        return 0;
    }
}
