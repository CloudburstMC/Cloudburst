package org.cloudburstmc.server.testutil;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import lombok.Getter;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.data.auth.AuthType;
import org.cloudburstmc.protocol.bedrock.data.auth.CertificateChainPayload;
import org.cloudburstmc.protocol.bedrock.netty.BedrockPacketWrapper;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.ServerJson;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.ProtocolInfo;
import org.cloudburstmc.server.network.nethernet.CloudNetherNetServerInitializer;
import org.cloudburstmc.server.network.nethernet.TestNetherNetInput;
import org.cloudburstmc.server.player.AuthenticatedPlayerData;
import org.cloudburstmc.server.player.CloudPlayer;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.lang.JoseException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A player logged in to the headless server over an in-memory connection. It goes through the
 * real login, spawn and packet handling, and is ticked in the order the server ticks players.
 */
public class TestPlayer {

    private static final int CHUNK_RADIUS = 6;
    private static final long NETWORK_TICK_MILLIS = 50;
    private static final long SPAWN_TIMEOUT_NANOS = 30_000_000_000L;

    private final EmbeddedChannel channel;
    private final BedrockServerSession session;
    private final Consumer<BedrockPacket> packetObserver;
    @Getter
    private final CloudPlayer player;
    private final List<BedrockPacket> replies = new ArrayList<>();

    private TestPlayer(EmbeddedChannel channel, BedrockServerSession session, CloudPlayer player,
                       Consumer<BedrockPacket> packetObserver) {
        this.channel = channel;
        this.session = session;
        this.player = player;
        this.packetObserver = packetObserver;
        channel.pipeline().addLast(new ClientReplies());
    }

    /**
     * Logs a new creative player in and moves it to the given position once it has spawned.
     *
     * @param name     the player name
     * @param level    the level to put the player in
     * @param position the feet position
     * @return the player
     */
    public static TestPlayer join(String name, CloudLevel level, Vector3f position) {
        return join(name, level, position, packet -> {});
    }

    public static TestPlayer join(String name, CloudLevel level, Vector3f position,
                                  Consumer<BedrockPacket> packetObserver) {
        return join(name, level, position, packetObserver, CloudPlayer::new);
    }

    public static TestPlayer join(String name, CloudLevel level, Vector3f position,
                                  Consumer<BedrockPacket> packetObserver,
                                  BiFunction<BedrockServerSession, AuthenticatedPlayerData, ? extends CloudPlayer> factory) {
        CloudServer server = HeadlessServer.get();
        AtomicReference<BedrockServerSession> created = new AtomicReference<>();
        EmbeddedChannel channel = new EmbeddedChannel(new CloudNetherNetServerInitializer(created::set));
        BedrockServerSession session = created.get();
        session.setCodec(ProtocolInfo.getDefaultPacketCodec());

        CloudPlayer player = factory.apply(session, AuthenticatedPlayerData.read(login(name)));
        TestPlayer test = new TestPlayer(channel, session, player, packetObserver);
        try {
            channel.runPendingTasks();
            server.addPlayer(new InetSocketAddress("127.0.0.1", 19132), player);
            player.loadLoginData();
            player.startGame(player.getLocation());
            player.teleportWithoutEvent(Location.from(position, 0, 0, level));

            RequestChunkRadiusPacket radius = new RequestChunkRadiusPacket();
            radius.setRadius(CHUNK_RADIUS);
            radius.setMaxRadius(CHUNK_RADIUS);
            test.receive(radius);

            test.awaitJoinProgress(level, player::isSpawned, "spawn");

            player.setGameMode(GameMode.CREATIVE);
            if (!player.teleportWithoutEvent(Location.from(position, 0, 0, level))) {
                throw new IllegalStateException("The test player could not teleport to " + position);
            }

            int chunkX = position.getFloorX() >> 4;
            int chunkZ = position.getFloorZ() >> 4;
            test.awaitJoinProgress(level, () -> player.isChunkSent(chunkX, chunkZ), "receive the teleport chunk");
            if (!player.acknowledgeTeleport(position)) {
                throw new IllegalStateException("The test player could not acknowledge teleport to " + position);
            }

            SetLocalPlayerAsInitializedPacket initialized = new SetLocalPlayerAsInitializedPacket();
            initialized.setRuntimeEntityId(player.getRuntimeId());
            test.receive(initialized);
            test.awaitJoinProgress(level, player::isClientInitialized, "acknowledge client initialization");
            test.drain();
        } catch (RuntimeException failure) {
            test.leave();
            throw failure;
        }

        return test;
    }

    /**
     * Puts the player at a position in its level as if it had moved there, without a teleport.
     *
     * @param position the feet position
     */
    public void moveTo(Vector3f position) {
        this.player.setPosition(position);
    }

    /**
     * Delivers a packet from the client. It is handled when the player next reads its input.
     *
     * @param packet the packet
     */
    public void receive(BedrockPacket packet) {
        TestNetherNetInput.receive(this.session, packet);
    }

    /**
     * Runs the work the server does for the player before the levels tick.
     */
    public void tickBeforeLevels() {
        if (!this.player.isConnected()) {
            throw new IllegalStateException("The test player was disconnected");
        }

        this.player.processNetworkInput();
    }

    /**
     * Runs the work the server does for the player after the levels tick.
     *
     * @param tick the server tick
     */
    public void tickAfterLevels(int tick) {
        this.player.tickConnection();
        this.player.tick(tick);
        this.player.flushNetworkUpdates();
        this.drain();
    }

    public void closeClientConnection() {
        this.channel.close();
        this.drain();
    }

    /**
     * Logs the player out.
     */
    public void leave() {
        this.player.close();
        HeadlessServer.get().removePlayer(this.player);
        this.drain();
        this.channel.finishAndReleaseAll();
    }

    private void awaitJoinProgress(CloudLevel level, BooleanSupplier ready, String step) {
        long deadline = System.nanoTime() + SPAWN_TIMEOUT_NANOS;
        while (!ready.getAsBoolean()) {
            if (!this.player.isConnected()) {
                throw new IllegalStateException("The test player was disconnected while joining");
            }

            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("The test player did not " + step + " in time");
            }

            level.promoteReadyChunks();
            this.player.processNetworkInput();
            this.player.flushNetworkUpdates();
            this.drain();
            Thread.onSpinWait();
        }
    }

    private void drain() {
        this.channel.runPendingTasks();
        this.channel.advanceTimeBy(NETWORK_TICK_MILLIS, TimeUnit.MILLISECONDS);
        this.channel.runScheduledPendingTasks();
        this.channel.runPendingTasks();
        this.channel.releaseOutbound();
        List<BedrockPacket> answers = List.copyOf(this.replies);
        this.replies.clear();
        answers.forEach(this::receive);
    }

    private static LoginPacket login(String name) {
        try {
            KeyPair keys = EncryptionUtils.createKeyPair();
            String publicKey = Base64.getEncoder().encodeToString(keys.getPublic().getEncoded());
            long now = System.currentTimeMillis() / 1000;
            String identity = sign(keys, publicKey, Map.of(
                    "extraData", Map.of(
                            "displayName", name,
                            "identity", UUID.nameUUIDFromBytes(name.getBytes()).toString(),
                            "XUID", ""),
                    "identityPublicKey", publicKey,
                    "nbf", now - 60,
                    "exp", now + 86400));
            Base64.Encoder base64 = Base64.getEncoder();
            Map<String, Object> clientClaims = new HashMap<>();
            clientClaims.put("LanguageCode", "en_US");
            clientClaims.put("GameVersion", ProtocolInfo.getDefaultPacketCodec().getMinecraftVersion());
            clientClaims.put("DeviceModel", "");
            clientClaims.put("ServerAddress", "127.0.0.1:19132");
            clientClaims.put("SkinId", "Standard_Custom");
            clientClaims.put("PlayFabId", "");
            clientClaims.put("SkinResourcePatch", base64.encodeToString(
                    "{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}".getBytes(StandardCharsets.UTF_8)));
            clientClaims.put("SkinData", base64.encodeToString(new byte[64 * 64 * 4]));
            clientClaims.put("SkinImageWidth", 64);
            clientClaims.put("SkinImageHeight", 64);
            clientClaims.put("CapeId", "");
            clientClaims.put("CapeData", "");
            clientClaims.put("CapeImageWidth", 0);
            clientClaims.put("CapeImageHeight", 0);
            clientClaims.put("SkinGeometryData", "");
            clientClaims.put("SkinAnimationData", "");
            clientClaims.put("SkinColor", "#0");
            clientClaims.put("ArmSize", "wide");
            clientClaims.put("ProfileHash", "");
            String clientData = sign(keys, publicKey, clientClaims);

            LoginPacket login = new LoginPacket();
            login.setProtocolVersion(ProtocolInfo.getDefaultPacketCodec().getProtocolVersion());
            login.setAuthPayload(new CertificateChainPayload(List.of(identity), AuthType.SELF_SIGNED));
            login.setClientJwt(clientData);
            return login;
        } catch (JoseException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sign(KeyPair keys, String publicKey, Map<String, Object> claims) throws JoseException {
        JsonWebSignature signature = new JsonWebSignature();
        signature.setAlgorithmHeaderValue(AlgorithmIdentifiers.ECDSA_USING_P384_CURVE_AND_SHA384);
        signature.setHeader("x5u", publicKey);
        signature.setPayload(ServerJson.MAPPER.writeValueAsString(claims));
        signature.setKey(keys.getPrivate());
        return signature.getCompactSerialization();
    }

    /**
     * Answers the packets a client must acknowledge, as the client would.
     */
    private class ClientReplies extends ChannelOutboundHandlerAdapter {

        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) throws Exception {
            if (message instanceof BedrockPacketWrapper wrapper) {
                TestPlayer.this.packetObserver.accept(wrapper.getPacket());
                if (wrapper.getPacket() instanceof ContainerClosePacket close && close.isServerInitiated()) {
                    ContainerClosePacket reply = new ContainerClosePacket();
                    reply.setId(close.getId());
                    reply.setType(close.getType());
                    reply.setServerInitiated(false);
                    TestPlayer.this.replies.add(reply);
                } else if (wrapper.getPacket() instanceof LevelChunkPacket chunk
                        && chunk.isRequestSubChunks() && chunk.getSubChunkLimit() > 0) {
                    this.requestSubChunks(chunk);
                }
            }

            super.write(context, message, promise);
        }

        private void requestSubChunks(LevelChunkPacket chunk) {
            SubChunkRequestPacket request = new SubChunkRequestPacket();
            request.setDimension(chunk.getDimension());
            request.setSubChunkPosition(Vector3i.from(chunk.getChunkX(),
                    TestPlayer.this.player.getLevel().getMinSectionY(), chunk.getChunkZ()));
            for (int section = 0; section < chunk.getSubChunkLimit(); section++) {
                request.getPositionOffsets().add(Vector3i.from(0, section, 0));
            }

            TestPlayer.this.replies.add(request);
        }
    }
}
