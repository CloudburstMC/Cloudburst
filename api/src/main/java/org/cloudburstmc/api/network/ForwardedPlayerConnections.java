package org.cloudburstmc.api.network;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

/**
 * Admits forwarded player connections. Available through plugin dependency injection.
 */
public interface ForwardedPlayerConnections {

    /**
     * Returns the configured player capacity to advertise to the proxy.
     */
    int getMaxPlayers();

    /**
     * Opens a connection for a forwarded player. Authenticate the proxy link before calling.
     * The server still validates the player's original login.
     * Packet and completion callbacks may run on a network thread and must not block.
     *
     * @param clientAddress   the resolved client address supplied by the proxy
     * @param protocolVersion the protocol negotiated with the client
     * @param sendPacket      callback receiving unbatched server packets in order, with their headers
     * @return a stage that completes when the connection can accept the login packet,
     * or fails if the connection is rejected
     */
    CompletionStage<ForwardedPlayerConnection> open(InetSocketAddress clientAddress, int protocolVersion, Consumer<byte[]> sendPacket);
}
