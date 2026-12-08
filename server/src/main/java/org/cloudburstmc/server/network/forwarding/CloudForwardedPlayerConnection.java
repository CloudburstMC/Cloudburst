package org.cloudburstmc.server.network.forwarding;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.network.ForwardedPlayerConnection;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class CloudForwardedPlayerConnection implements ForwardedPlayerConnection {

    private static final int MAX_PACKET_BYTES = 6 * 1024 * 1024;
    private static final int MAX_PENDING_BYTES = 8 * 1024 * 1024;
    private static final int MAX_PENDING_PACKETS = 256;

    private final PlayerChannel channel;
    private final CompletableFuture<Void> closed = new CompletableFuture<>();
    private final AtomicInteger pendingBytes = new AtomicInteger();
    private final Semaphore pendingPackets = new Semaphore(MAX_PENDING_PACKETS);

    private CloudForwardedPlayerConnection(InetSocketAddress clientAddress, Consumer<byte[]> sendPacket) {
        this.channel = new PlayerChannel(clientAddress, sendPacket);
        this.channel.closeFuture().addListener(_ -> this.closed.complete(null));
    }

    @SuppressWarnings("resource")
    public static CompletionStage<ForwardedPlayerConnection> open(EventLoopGroup eventLoops, InetSocketAddress clientAddress, Consumer<byte[]> sendPacket, ChannelHandler initializer) {
        CloudForwardedPlayerConnection connection = new CloudForwardedPlayerConnection(clientAddress, sendPacket);
        PlayerChannel channel = connection.channel;
        channel.pipeline().addLast(initializer);
        CompletableFuture<ForwardedPlayerConnection> ready = new CompletableFuture<>();
        eventLoops.register(channel).addListener(future -> {
            if (!future.isSuccess()) {
                ready.completeExceptionally(future.cause());
                return;
            }

            try {
                channel.eventLoop().execute(() -> {
                    if (channel.isActive()) {
                        ready.complete(connection);
                    } else {
                        ready.completeExceptionally(new IllegalStateException("The forwarded connection was rejected"));
                    }
                });
            } catch (RejectedExecutionException exception) {
                channel.close();
                ready.completeExceptionally(exception);
            }
        });

        return ready.minimalCompletionStage();
    }

    @Override
    @SuppressWarnings("resource")
    public boolean receive(byte[] packet) {
        int length = packet.length;
        if (!this.channel.isActive()) {
            return false;
        }

        if (length == 0 || length > MAX_PACKET_BYTES || !this.pendingPackets.tryAcquire()) {
            this.close();
            return false;
        }

        if (this.pendingBytes.addAndGet(length) > MAX_PENDING_BYTES) {
            this.releaseInput(length);
            this.close();
            return false;
        }

        byte[] copy = packet.clone();
        try {
            this.channel.eventLoop().execute(() -> {
                try {
                    if (this.channel.isActive()) {
                        this.channel.pipeline().fireChannelRead(Unpooled.wrappedBuffer(copy));
                        this.channel.pipeline().fireChannelReadComplete();
                    }
                } finally {
                    this.releaseInput(length);
                }
            });

            return true;
        } catch (RejectedExecutionException exception) {
            this.releaseInput(length);
            this.close();
            return false;
        }
    }

    @Override
    public CompletionStage<Void> closed() {
        return this.closed.minimalCompletionStage();
    }

    @Override
    public void close() {
        this.channel.close();
    }

    private void releaseInput(int length) {
        this.pendingBytes.addAndGet(-length);
        this.pendingPackets.release();
    }

    private static class PlayerChannel extends AbstractChannel {

        private static final ChannelMetadata METADATA = new ChannelMetadata(false);

        private final ChannelConfig config = new DefaultChannelConfig(this);
        private final InetSocketAddress clientAddress;
        private final Consumer<byte[]> sendPacket;
        private volatile boolean open = true;

        private PlayerChannel(InetSocketAddress clientAddress, Consumer<byte[]> sendPacket) {
            super(null);
            this.clientAddress = clientAddress;
            this.sendPacket = sendPacket;
        }

        @Override
        public ChannelConfig config() {
            return this.config;
        }

        @Override
        public ChannelMetadata metadata() {
            return METADATA;
        }

        @Override
        public boolean isOpen() {
            return this.open;
        }

        @Override
        public boolean isActive() {
            return this.open && this.isRegistered();
        }

        @Override
        protected boolean isCompatible(EventLoop loop) {
            return true;
        }

        @Override
        protected @Nullable SocketAddress localAddress0() {
            return null;
        }

        @Override
        protected InetSocketAddress remoteAddress0() {
            return this.clientAddress;
        }

        @Override
        protected AbstractUnsafe newUnsafe() {
            return new AbstractUnsafe() {
                @Override
                public void connect(SocketAddress remoteAddress, SocketAddress localAddress, ChannelPromise promise) {
                    promise.setFailure(new UnsupportedOperationException("Forwarded channels cannot connect"));
                }
            };
        }

        @Override
        protected void doBind(SocketAddress localAddress) {
            throw new UnsupportedOperationException("Forwarded channels cannot bind");
        }

        @Override
        protected void doDisconnect() {
            this.doClose();
        }

        @Override
        protected void doClose() {
            this.open = false;
        }

        @Override
        protected void doBeginRead() {
        }

        @Override
        protected void doWrite(ChannelOutboundBuffer outbound) {
            while (outbound.current() instanceof ByteBuf buffer) {
                byte[] packet = new byte[buffer.readableBytes()];
                buffer.getBytes(buffer.readerIndex(), packet);
                try {
                    this.sendPacket.accept(packet);
                } catch (RuntimeException exception) {
                    outbound.remove(exception);
                    this.pipeline().fireExceptionCaught(exception);
                    return;
                }
                outbound.remove();
            }
        }

        @Override
        protected Object filterOutboundMessage(Object message) {
            if (!(message instanceof ByteBuf)) {
                throw new UnsupportedOperationException("Expected an encoded packet");
            }

            return message;
        }
    }
}
