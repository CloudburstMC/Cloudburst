package org.cloudburstmc.server.network.forwarding;

import lombok.RequiredArgsConstructor;
import org.cloudburstmc.api.network.ForwardedPlayerConnection;
import org.cloudburstmc.api.network.ForwardedPlayerConnections;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.network.CloudNetwork;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

@RequiredArgsConstructor
public class CloudForwardedPlayerConnections implements ForwardedPlayerConnections {

    private final CloudServer server;

    @Override
    public int getMaxPlayers() {
        return this.server.getMaxPlayers();
    }

    @Override
    public CompletionStage<ForwardedPlayerConnection> open(InetSocketAddress clientAddress, int protocolVersion, Consumer<byte[]> sendPacket) {
        CloudNetwork network = this.server.getNetwork();
        if (network == null) {
            return CompletableFuture.failedStage(new IllegalStateException("The server network has not started"));
        }
        return network.openForwardedPlayer(clientAddress, protocolVersion, sendPacket);
    }
}
