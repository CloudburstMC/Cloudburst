package org.cloudburstmc.api.network;

import java.util.concurrent.CompletionStage;

/**
 * A player connection carried by a trusted proxy.
 */
public interface ForwardedPlayerConnection extends AutoCloseable {

    /**
     * Queues one unbatched client packet, including its packet header.
     * The first packet must be the original client login packet.
     *
     * @param packet the packet bytes, copied before this method returns
     * @return whether the packet was queued; if not, close the player's session on the proxy
     */
    boolean receive(byte[] packet);

    /**
     * Returns a stage that completes when the connection closes.
     * Completion callbacks must not block.
     */
    CompletionStage<Void> closed();

    /**
     * Closes this connection without sending a disconnect packet.
     */
    @Override
    void close();
}
