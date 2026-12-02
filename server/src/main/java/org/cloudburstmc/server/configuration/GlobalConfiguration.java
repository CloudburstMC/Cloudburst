package org.cloudburstmc.server.configuration;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.*;
import org.cloudburstmc.api.configuration.Configuration;
import org.cloudburstmc.server.configuration.file.YamlConfigurationLoader;
import org.cloudburstmc.server.configuration.type.NetworkCompression;
import org.cloudburstmc.server.configuration.type.SignalingMode;
import org.cloudburstmc.server.configuration.validation.ConfigurationProblem;
import org.cloudburstmc.server.configuration.validation.ConfigurationValidationException;
import org.cloudburstmc.server.configuration.validation.SettingConstraint;
import org.cloudburstmc.server.configuration.validation.SettingsValidation;
import org.cloudburstmc.server.network.PacketLimiter;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.*;

@Getter
@EqualsAndHashCode
@ToString
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE)
@JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
public class GlobalConfiguration {

    @Builder.Default
    private Spark spark = new Spark();

    @Builder.Default
    private Settings settings = Settings.defaults();

    @Builder.Default
    private Network network = new Network();

    @Builder.Default
    private LevelStorage levelStorage = LevelStorage.defaults();

    @Builder.Default
    private ChunkGeneration chunkGeneration = new ChunkGeneration();

    @Builder.Default
    private ChunkSystem chunkSystem = new ChunkSystem();

    @Builder.Default
    private TicksPer ticksPer = TicksPer.defaults();

    @Builder.Default
    private Debug debug = Debug.defaults();

    @Builder.Default
    private Player player = Player.defaults();

    @Builder.Default
    private Movement movement = new Movement();

    @Builder.Default
    private Interaction interaction = new Interaction();

    @Builder.Default
    private Map<String, LevelDefinition> levels = new HashMap<>();

    public static GlobalConfiguration fromFile(Path file) {
        try {
            Configuration configuration = new YamlConfigurationLoader().load(file);
            GlobalConfiguration yaml = ServerConfigurationMappers.SETTINGS.convertValue(
                    configuration.getValues(false), GlobalConfiguration.class);

            SettingsValidation.validate(file, yaml);
            yaml.network.validatePacketLimits(file);
            yaml.freezeCollections();

            return yaml;
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read server configuration: " + file, e);
        } catch (ConfigurationValidationException e) {
            throw e;
        } catch (RuntimeException e) {
            throw SettingsValidation.mappingFailure(file, e);
        }
    }

    public Map<String, LevelDefinition> getLevels() {
        return Map.copyOf(levels);
    }

    public ObjectNode getRootNode() {
        return ServerConfigurationMappers.SETTINGS.valueToTree(this);
    }

    private void freezeCollections() {
        network.freezeCollections();
        levels = Map.copyOf(levels);
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Spark {

        @Builder.Default
        private boolean enabled = true;
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Network {

        @Builder.Default
        private SignalingMode signalingMode = SignalingMode.BUILTIN;

        @Builder.Default
        private List<String> mediaProxyRelays = List.of();

        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int maxConnections = 128;

        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int maxConnectionsPerAddress = 8;

        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int maxPendingJoins = 64;

        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int loginTimeoutSeconds = 120;

        @Builder.Default
        private BuiltinSignaling builtin = new BuiltinSignaling();

        @Builder.Default
        private ExternalSignaling nxs = new ExternalSignaling();

        @Builder.Default
        private NetworkCompression compressionAlgorithm = NetworkCompression.ZLIB;

        @Builder.Default
        private List<PacketLimit> packetLimits = PacketLimit.DEFAULTS;

        public List<String> getMediaProxyRelays() {
            return List.copyOf(this.mediaProxyRelays);
        }

        private void validatePacketLimits(Path file) {
            List<ConfigurationProblem> problems = new ArrayList<>();
            for (int i = 0; i < this.packetLimits.size(); i++) {
                for (String name : this.packetLimits.get(i).getPackets()) {
                    if (PacketLimiter.packetType(name).isEmpty()) {
                        problems.add(new ConfigurationProblem("network.packet-limits[" + i + "].packets", name, "must name a packet type"));
                    }
                }
            }

            if (!problems.isEmpty()) {
                throw new ConfigurationValidationException(file, problems);
            }
        }

        private void freezeCollections() {
            this.mediaProxyRelays = List.copyOf(this.mediaProxyRelays);
            this.packetLimits = this.packetLimits.stream().map(PacketLimit::frozen).toList();
            this.builtin.freezeCollections();
            this.nxs.advertisedAddresses = List.copyOf(this.nxs.advertisedAddresses);
        }
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class PacketLimit {

        static final List<PacketLimit> DEFAULTS = List.of(
                new PacketLimit(List.of("TextPacket", "BookEditPacket"), 10, 50),
                new PacketLimit(List.of("PlayerSkinPacket"), 10, 50),
                new PacketLimit(List.of("PositionTrackingDBClientRequestPacket"), 20, 60));

        @Builder.Default
        private List<String> packets = List.of();

        @SettingConstraint(min = 0, minInclusive = false)
        private double rate;

        @SettingConstraint(min = 1)
        private int burst;

        private PacketLimit frozen() {
            return new PacketLimit(List.copyOf(this.packets), this.rate, this.burst);
        }
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class BuiltinSignaling {

        @Builder.Default
        @SettingConstraint(min = 0, max = 65535)
        private int mediaPort = 0;

        @Builder.Default
        private String identityFile = "nethernet/identity.pem";

        @Builder.Default
        private List<String> advertisedAddresses = List.of();

        @Builder.Default
        private List<String> stunServers = List.of();

        @Builder.Default
        private String tlsCertificate = "";

        @Builder.Default
        private String tlsPrivateKey = "";

        @Builder.Default
        @ToString.Exclude
        private String tlsPassword = "";

        @Builder.Default
        private List<String> forwardedForProxies = List.of();

        @Builder.Default
        private List<String> proxyProtocolProxies = List.of();

        private boolean preferProxiedAddress;

        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int handshakeTimeoutSeconds = 30;

        public List<String> getAdvertisedAddresses() {
            return List.copyOf(this.advertisedAddresses);
        }

        public List<String> getStunServers() {
            return List.copyOf(this.stunServers);
        }

        public List<String> getForwardedForProxies() {
            return List.copyOf(this.forwardedForProxies);
        }

        public List<String> getProxyProtocolProxies() {
            return List.copyOf(this.proxyProtocolProxies);
        }

        private void freezeCollections() {
            this.advertisedAddresses = List.copyOf(this.advertisedAddresses);
            this.stunServers = List.copyOf(this.stunServers);
            this.forwardedForProxies = List.copyOf(this.forwardedForProxies);
            this.proxyProtocolProxies = List.copyOf(this.proxyProtocolProxies);
        }
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class ExternalSignaling {

        @Builder.Default
        private String endpoint = "";

        @Builder.Default
        @ToString.Exclude
        private String token = "";

        @Builder.Default
        @SettingConstraint(min = 0, max = 65535)
        private int mediaPort = 0;

        @Builder.Default
        private List<String> advertisedAddresses = List.of();

        private boolean connectionChecks;
        private boolean assistedJoins;
        private boolean stunDiscovery;
        private boolean deregisterOnShutdown;

        public List<String> getAdvertisedAddresses() {
            return List.copyOf(this.advertisedAddresses);
        }
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class ChunkGeneration {

        @Builder.Default
        @SettingConstraint(min = 0)
        private int loadConcurrency = 4;

        @Builder.Default
        @SettingConstraint(min = 0)
        private int generationConcurrency = 0;

        @Builder.Default
        @SettingConstraint(min = 0)
        private int saveConcurrency = 8;
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class ChunkSystem {

        @Builder.Default
        @SettingConstraint(max = 32767)
        private int ioThreads = -1;

        @Builder.Default
        @SettingConstraint(max = 32767)
        private int workerThreads = -1;

        public int resolveIoThreads() {
            return Math.max(1, this.ioThreads);
        }

        public int resolveWorkerThreads(int availableProcessors) {
            if (availableProcessors < 1) {
                throw new IllegalArgumentException("Available processor count must be positive");
            }

            if (this.workerThreads > 0) {
                return this.workerThreads;
            }

            int threads = availableProcessors / 2;
            if (threads <= 4) {
                return threads <= 3 ? 1 : 2;
            }

            return threads / 2;
        }
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record Debug(
            List<String> ignoredPackets,
            boolean uncaughtExceptionReports,
            boolean commands) {
        public Debug {
            if (ignoredPackets != null) {
                ignoredPackets = Collections.unmodifiableList(new ArrayList<>(ignoredPackets));
            }
        }

        public static Debug defaults() {
            return new Debug(Collections.emptyList(), true, false);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Debug read(Map<String, Object> values) {
            return RecordSettings.decode(Debug.class, values, defaults(), false);
        }
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record LevelStorage(
            String defaultFormat) {
        public static LevelStorage defaults() {
            return new LevelStorage("minecraft:leveldb");
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static LevelStorage read(Map<String, Object> values) {
            return RecordSettings.decode(LevelStorage.class, values, defaults(), false);
        }
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Movement {

        // How many ticks of movement history to retain for server-side rewind
        // corrections. 40 ticks covers a 2-second round trip at 20 tps.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private int rewindHistorySize = 40;

        // Maximum distance (blocks) a player may claim to have moved in a
        // single input packet before the position is rejected outright.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private float maxPositionDelta = 50.0f;

        // Speed cap in blocks squared per tick squared. Moves exceeding this
        // rate are reverted. Gliding and active flight are exempt.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private float maxSpeedThreshold = 20.0f;

        // When true, the speed cap is halved.
        @Builder.Default
        private boolean strictMovement = false;

        // Minimum collision discrepancy, in blocks, that sends a correction.
        // Rejected positions within this threshold are still not applied.
        @Builder.Default
        @SettingConstraint(min = 0)
        private float positionAcceptanceThreshold = 0.5f;

        // When true, the player dismount position is strictly corrected on
        // high-latency connections.
        @Builder.Default
        private boolean strictDismount = false;
    }

    @Getter
    @EqualsAndHashCode
    @ToString
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonAutoDetect(
            fieldVisibility = JsonAutoDetect.Visibility.ANY,
            getterVisibility = JsonAutoDetect.Visibility.NONE,
            isGetterVisibility = JsonAutoDetect.Visibility.NONE)
    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public static class Interaction {

        // When true, entity interaction packets are validated more strictly.
        @Builder.Default
        private boolean strictEntityInteractions = false;

        // Maximum angle difference (0 to 1) between look direction and attack
        // direction. 0 allows up to 90 degrees of divergence; 1 requires an
        // exact match.
        @Builder.Default
        @SettingConstraint(min = 0, max = 1)
        private float attackDirectionThreshold = 0.85f;

        // Multiplier applied to the server-side block-breaking reach distance.
        // Values above 1.0 give players extra reach tolerance.
        @Builder.Default
        @SettingConstraint(min = 0, minInclusive = false)
        private float blockBreakReachScalar = 1.5f;
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record Player(
            @SettingConstraint(min = 0) int userCacheSize,
            boolean saveUserCacheOnStopOnly,
            @SettingConstraint(min = 0) int skinChangeCooldown,
            boolean savePlayerData) {
        public static Player defaults() {
            return new Player(1000, false, 30, true);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Player read(Map<String, Object> values) {
            return RecordSettings.decode(Player.class, values, defaults(), false);
        }
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record Settings(
            String shutdownMessage,
            boolean forceLanguage,
            String language,
            boolean deprecatedVerbose,
            boolean upnp) {
        public static Settings defaults() {
            return new Settings("Server closed", false, "en_US", true, false);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Settings read(Map<String, Object> values) {
            return RecordSettings.decode(Settings.class, values, defaults(), false);
        }
    }

    @JsonNaming(PropertyNamingStrategies.KebabCaseStrategy.class)
    public record TicksPer(
            @SettingConstraint(min = 0) int autosave,
            @SettingConstraint(min = 0) int animalSpawns,
            @SettingConstraint(min = 0) int monsterSpawns,
            @SettingConstraint(min = 0, minInclusive = false) int cacheCleanup) {
        public static TicksPer defaults() {
            return new TicksPer(6000, 400, 1, 900);
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static TicksPer read(Map<String, Object> values) {
            return RecordSettings.decode(TicksPer.class, values, defaults(), false);
        }
    }
}
