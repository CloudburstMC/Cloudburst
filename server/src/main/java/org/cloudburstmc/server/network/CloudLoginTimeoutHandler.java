package org.cloudburstmc.server.network;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.concurrent.ScheduledFuture;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.concurrent.TimeUnit;

/**
 * Times out a connection that does not finish joining, even if packets are still arriving.
 */
@RequiredArgsConstructor(access = AccessLevel.PUBLIC)
public class CloudLoginTimeoutHandler extends ChannelInboundHandlerAdapter {

    private final int timeoutSeconds;
    private ScheduledFuture<?> timeout;

    @Override
    @SuppressWarnings("resource")
    public void channelActive(ChannelHandlerContext context) {
        if (this.timeout == null) {
            this.timeout = context.executor().schedule(() -> {
                if (!CloudBedrockPeer.hasPendingDisconnect(context.channel())) {
                    context.close();
                }
            }, this.timeoutSeconds, TimeUnit.SECONDS);
        }

        context.fireChannelActive();
    }

    @Override
    public void channelInactive(ChannelHandlerContext context) {
        this.cancelTimeout();
        context.fireChannelInactive();
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext context) throws Exception {
        this.cancelTimeout();
        super.handlerRemoved(context);
    }

    private void cancelTimeout() {
        if (this.timeout != null) {
            this.timeout.cancel(false);
            this.timeout = null;
        }
    }
}
