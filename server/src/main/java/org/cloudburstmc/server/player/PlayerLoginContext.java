package org.cloudburstmc.server.player;

import io.netty.channel.ChannelFutureListener;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.ban.BanEntry;
import org.cloudburstmc.api.event.player.PlayerAsyncSpawnLocationEvent;
import org.cloudburstmc.api.event.player.PlayerConnectionValidateLoginEvent;
import org.cloudburstmc.api.event.player.PlayerLoginResult;
import org.cloudburstmc.api.event.player.QuitReason;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.PlayerSpawnLocation;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.data.DisconnectFailReason;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.cloudburstmc.server.locale.LocaleManager;
import org.cloudburstmc.server.network.CloudBedrockPeer;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * Joins pre-login validation and resource pack completion before constructing the player.
 * Completion runs on the server thread. Rejection may originate on a network or login thread.
 */
@Log4j2
public class PlayerLoginContext {

    @Getter
    private final BedrockServerSession session;
    private final CloudServer server;
    private final AtomicBoolean disconnected = new AtomicBoolean();

    @Getter
    @Setter
    private AuthenticatedPlayerData playerData;
    @Getter
    @Setter
    private volatile boolean clientCacheEnabled;

    private boolean preLoginComplete;
    private boolean resourcePacksComplete;
    private boolean initializationStarted;

    public PlayerLoginContext(BedrockServerSession session, CloudServer server) {
        this.session = session;
        this.server = server;
    }

    public void completePreLogin() {
        this.requireServerThread();
        this.preLoginComplete = true;
        this.initializePlayerIfReady();
    }

    public void completeResourcePacks() {
        this.requireServerThread();
        this.resourcePacksComplete = true;
        this.initializePlayerIfReady();
    }

    public void disconnect(DisconnectFailReason reason, Component message) {
        if (this.disconnected.compareAndSet(false, true)) {
            ((CloudBedrockPeer) this.session.getPeer()).disconnectSession(this.session, reason, message, this.locale());
        }
    }

    /**
     * Returns the player's locale once the login is authenticated, otherwise the server's locale.
     */
    public Locale locale() {
        AuthenticatedPlayerData data = this.playerData;
        if (data != null) {
            return data.getLocale();
        }

        return Objects.requireNonNullElse(this.server.getLanguage().getLocale(), LocaleManager.FALLBACK_LOCALE);
    }

    public boolean isActive() {
        return !this.disconnected.get() && this.session.getPeer().isConnected();
    }

    private void requireServerThread() {
        if (!this.server.isPrimaryThread()) {
            throw new IllegalStateException("Login completion must run on the server thread");
        }
    }

    private void initializePlayerIfReady() {
        if (!this.preLoginComplete || !this.resourcePacksComplete || this.initializationStarted || !this.isActive()) {
            return;
        }

        this.initializationStarted = true;
        CloudPlayer player = null;
        try {
            if (!this.validateAdmission()) {
                return;
            }

            player = this.createPlayer();
            player.loadLoginData();
            if (!player.isConnected() || !this.isActive()) {
                return;
            }

            this.selectSpawn(player);
        } catch (RuntimeException failure) {
            this.failInitialization(player, failure);
        }
    }

    private void selectSpawn(CloudPlayer player) {
        Location location = player.getLocation();
        PlayerSpawnLocation spawn = new PlayerSpawnLocation(location.getLevel().getId(), location.getPosition(), location.getYaw(), location.getPitch());
        PlayerAsyncSpawnLocationEvent event = new PlayerAsyncSpawnLocationEvent(
                player.getProfile(), spawn,
                this.server.getLevels().stream().map(CloudLevel::getId).collect(Collectors.toUnmodifiableSet())
        );

        if (!this.server.getNetwork().executeLogin(() -> this.dispatchSpawnSelection(player, event))) {
            player.disconnect(null, Component.translatable("disconnectionScreen.serverFull"), DisconnectFailReason.SERVER_FULL, QuitReason.KICKED);
        }
    }

    private void dispatchSpawnSelection(CloudPlayer player, PlayerAsyncSpawnLocationEvent event) {
        try {
            if (this.isActive()) {
                this.server.getEventManager().fire(event);
            }

            PlayerSpawnLocation selection = event.getSpawnLocation();
            this.server.getGlobalScheduler().execute(null, () -> this.prepareSpawn(player, selection));
        } catch (RuntimeException failure) {
            this.server.getGlobalScheduler().execute(null, () -> this.failInitialization(player, failure));
        }
    }

    private void prepareSpawn(CloudPlayer player, PlayerSpawnLocation selection) {
        if (!this.isActive() || !player.isConnected()) {
            player.close();
            return;
        }

        try {
            CloudLevel level = this.server.getLevel(selection.levelId());
            if (level == null) {
                throw new IllegalStateException("Initial spawn level is no longer loaded: " + selection.levelId());
            }

            Location location = Location.from(selection.position(), selection.yaw(), selection.pitch(), level);
            CompletableFuture<CloudChunk> chunkFuture = level.getChunkFuture(location.getChunkX(), location.getChunkZ());

            ChannelFutureListener cancelLoad = ignored -> chunkFuture.cancel(false);
            this.session.getPeer().getChannel().closeFuture().addListener(cancelLoad);
            chunkFuture.whenComplete((chunk, failure) -> {
                this.session.getPeer().getChannel().closeFuture().removeListener(cancelLoad);
                this.completeInitialization(player, location, failure);
            });
        } catch (RuntimeException failure) {
            this.failInitialization(player, failure);
        }
    }

    private void completeInitialization(CloudPlayer player, Location location, @Nullable Throwable failure) {
        if (!this.server.isPrimaryThread()) {
            this.server.getGlobalScheduler().execute(null, () -> this.completeInitialization(player, location, failure));
            return;
        }

        if (!this.isActive() || !player.isConnected()) {
            player.close();
            return;
        }

        if (failure != null) {
            this.failInitialization(player, failure);
            return;
        }

        try {
            if (this.server.getLevel(location.getLevel().getId()) != location.getLevel()) {
                throw new IllegalStateException("Initial spawn level was unloaded: " + location.getLevel().getId());
            }

            player.setClientCacheEnabled(this.clientCacheEnabled);
            player.startGame(location);
        } catch (RuntimeException exception) {
            this.failInitialization(player, exception);
        }
    }

    private void failInitialization(@Nullable CloudPlayer player, Throwable failure) {
        log.error("Failed to initialize player", failure);
        try {
            if (player != null) {
                player.close();
            }
        } finally {
            if (player != null) {
                this.server.removePlayer(player);
            }

            this.session.getPeer().getChannel().close();
        }
    }

    private boolean validateAdmission() {
        if (this.playerData.isAuthenticated()) {
            this.server.claimReservedEntries(this.playerData.getUniqueId(), this.playerData.getName());
        }

        InetSocketAddress address = (InetSocketAddress) this.session.getSocketAddress();
        Collection<CloudPlayer> onlinePlayers = this.server.getOnlinePlayers().values();
        PlayerLoginResult result = PlayerLoginResult.ALLOWED;
        Component message = Component.empty();

        BanEntry<UUID> playerBan = this.server.getPlayerBanList().getBanEntry(this.playerData.getUniqueId());
        BanEntry<InetAddress> addressBan = address.getAddress() == null ? null : this.server.getIpBanList().getBanEntry(address.getAddress());
        if (playerBan != null) {
            result = PlayerLoginResult.KICK_BANNED;
            message = BanMessages.player(playerBan);
        } else if (addressBan != null) {
            result = PlayerLoginResult.KICK_BANNED;
            message = BanMessages.address(addressBan);
        } else if (!this.server.mayJoin(this.playerData.getUniqueId())) {
            result = PlayerLoginResult.KICK_WHITELIST;
            message = Component.translatable("disconnectionScreen.notAllowed");
        } else if (onlinePlayers.size() >= this.server.getMaxPlayers()
                && !this.server.canBypassPlayerLimit(this.playerData.getUniqueId())
                && onlinePlayers.stream().noneMatch(player ->
                        player.getServerId().equals(this.playerData.getUniqueId())
                        || player.getName().equalsIgnoreCase(this.playerData.getName()))) {
            result = PlayerLoginResult.KICK_FULL;
            message = Component.translatable("disconnectionScreen.serverFull");
        }

        PlayerConnectionValidateLoginEvent event = new PlayerConnectionValidateLoginEvent(this.playerData, this.playerData, address, result, message);
        this.server.getEventManager().fire(event);
        if (!this.isActive()) {
            return false;
        }

        if (event.getLoginResult() == PlayerLoginResult.ALLOWED) {
            return true;
        }

        this.disconnect(disconnectReason(event.getLoginResult()), event.kickMessage());
        return false;
    }

    public static DisconnectFailReason disconnectReason(PlayerLoginResult result) {
        return switch (result) {
            case KICK_FULL -> DisconnectFailReason.SERVER_FULL;
            case KICK_WHITELIST -> DisconnectFailReason.NOT_ALLOWED;
            case KICK_BANNED, KICK_OTHER -> DisconnectFailReason.KICKED;
            case ALLOWED -> throw new IllegalArgumentException("Allowed login has no disconnect reason");
        };
    }

    private CloudPlayer createPlayer() {
        CloudPlayer player = new CloudPlayer(this.session, this.playerData);
        this.server.addPlayer(this.session.getSocketAddress(), player);
        return player;
    }
}
