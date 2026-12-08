package org.cloudburstmc.server.configuration;

import org.cloudburstmc.api.configuration.Configuration;
import org.cloudburstmc.api.configuration.ConfigurationPath;
import org.cloudburstmc.api.level.Difficulty;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.server.ServerFileLayout;
import org.cloudburstmc.server.configuration.file.YamlConfigurationLoader;
import org.cloudburstmc.server.configuration.type.LevelDimension;
import org.cloudburstmc.server.configuration.validation.ConfigurationProblem;
import org.cloudburstmc.server.configuration.validation.ConfigurationValidationException;
import org.cloudburstmc.server.configuration.validation.SettingsValidation;
import org.cloudburstmc.server.persistence.AtomicFiles;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Owns validated server settings and their persistence.
 */
public class ServerConfigurations {

    private static final Set<String> PROPERTY_KEYS = RecordSettings.keys(DedicatedServerProperties.class);

    private final ServerFileLayout layout;
    private final Path propertiesPath;
    private final Map<String, String> propertyOverrides;
    private volatile Snapshot snapshot;

    private ServerConfigurations(ServerFileLayout layout, Map<String, String> propertyOverrides, Snapshot snapshot) {
        this.layout = layout;
        this.propertiesPath = layout.properties();
        this.propertyOverrides = propertyOverrides;
        this.snapshot = snapshot;
    }

    /**
     * Loads all settings and saves server properties, including the overrides, back to disk.
     *
     * @param propertyOverrides server property values that replace the values read from disk
     */
    public static ServerConfigurations load(ServerFileLayout layout, Map<String, String> propertyOverrides) {
        Objects.requireNonNull(layout, "layout");
        Map<String, String> overrides = Map.copyOf(propertyOverrides);
        ServerConfigurations configuration = new ServerConfigurations(layout, overrides, readSnapshot(layout, overrides, true, Set.of()));
        configuration.saveProperties(configuration.snapshot.properties());
        return configuration;
    }

    public synchronized void reload() {
        Snapshot replacement = readSnapshot(layout, propertyOverrides, false, snapshot.runtimeSettings().keySet());
        requireReloadable(snapshot, replacement);
        snapshot = replacement;
    }

    public List<String> getUnknownPropertyKeys() {
        return this.snapshot.unknownPropertyKeys();
    }

    public LevelConfiguration getLevelConfiguration(String name) {
        Snapshot current = snapshot;
        LevelConfiguration settings = current.runtimeSettings().get(Objects.requireNonNull(name, "name"));
        if (settings == null) {
            throw new IllegalStateException("Settings have not been initialized for level: " + name);
        }

        return settings;
    }

    public synchronized void initializeLevelConfiguration(String name) {
        Snapshot current = snapshot;
        if (current.runtimeSettings().containsKey(name)) {
            return;
        }

        try {
            Configuration defaults = new YamlConfigurationLoader().create();
            Map<?, ?> values = ServerConfigurationMappers.SETTINGS.convertValue(current.defaults(), Map.class);
            values.forEach((key, value) -> defaults.set(ConfigurationPath.key(key.toString()), value));
            LevelConfiguration settings = LevelConfigurationFiles.level(layout.level(name), defaults);
            Map<String, LevelConfiguration> runtime = new LinkedHashMap<>(current.runtimeSettings());
            runtime.put(name, settings);
            snapshot = new Snapshot(current.properties(), current.unknownPropertyKeys(), current.global(), current.defaults(), current.levels(), Map.copyOf(runtime));
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to load settings for level " + name, e);
        }
    }

    public synchronized void createLevelConfiguration(String name) {
        try {
            ConfigurationTemplates.ensure(layout.level(name), "cloudburst-level.yml", snapshot.global().getSettings().language(), true);
            initializeLevelConfiguration(name);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to create settings for level " + name, e);
        }
    }

    public String getMotd() {
        return snapshot.properties().motd();
    }

    public void setMotd(String value) {
        updateProperties("motd", value);
    }

    public String getSubMotd() {
        return snapshot.properties().subMotd();
    }

    public void setSubMotd(String value) {
        updateProperties("sub-motd", value);
    }

    public int getServerPort() {
        return snapshot.properties().serverPort();
    }

    public String getServerIp() {
        return snapshot.properties().serverIp();
    }

    public boolean isOnlineMode() {
        return snapshot.properties().onlineMode();
    }

    public int getMaxPlayers() {
        return snapshot.properties().maxPlayers();
    }

    public void setMaxPlayers(int value) {
        updateProperties("max-players", value);
    }

    public int getViewDistance() {
        return snapshot.properties().viewDistance();
    }

    public int getSimulationDistance() {
        return snapshot.properties().simulationDistance();
    }

    public boolean isWhitelist() {
        return snapshot.properties().whitelist();
    }

    public void setWhitelist(boolean value) {
        updateProperties("whitelist", value);
    }

    public boolean isEnforceWhitelist() {
        return snapshot.properties().enforceWhitelist();
    }

    public void setEnforceWhitelist(boolean value) {
        updateProperties("enforce-whitelist", value);
    }

    public String getLevelName() {
        return snapshot.properties().levelName();
    }

    public GameMode getGamemode() {
        return SettingNames.byName(GameMode.class, snapshot.properties().gamemode());
    }

    public void setGamemode(GameMode gameMode) {
        updateProperties("gamemode", SettingNames.name(gameMode));
    }

    public boolean isForceGamemode() {
        return snapshot.properties().forceGamemode();
    }

    public Difficulty getDifficulty() {
        return SettingNames.byName(Difficulty.class, snapshot.properties().difficulty());
    }

    public void setDifficulty(Difficulty difficulty) {
        updateProperties("difficulty", SettingNames.name(difficulty));
    }

    public boolean isHardcore() {
        return snapshot.properties().hardcore();
    }

    public int getSpawnProtection() {
        return snapshot.properties().spawnProtection();
    }

    public void setSpawnProtection(int value) {
        updateProperties("spawn-protection", value);
    }

    public int getOpPermissionLevel() {
        return snapshot.properties().opPermissionLevel();
    }

    public boolean isAllowFlight() {
        return snapshot.properties().allowFlight();
    }

    public boolean isRequireResourcePack() {
        return snapshot.properties().requireResourcePack();
    }

    public int getPlayerIdleTimeout() {
        return snapshot.properties().playerIdleTimeout();
    }

    public void setPlayerIdleTimeout(int value) {
        updateProperties("player-idle-timeout", value);
    }

    public int getNetworkCompressionThreshold() {
        return snapshot.properties().networkCompressionThreshold();
    }

    public int getRateLimit() {
        return snapshot.properties().rateLimit();
    }

    public boolean isLogIps() {
        return snapshot.properties().logIps();
    }

    public long getMaxTickTime() {
        return snapshot.properties().maxTickTime();
    }

    public GlobalConfiguration.Spark getSpark() {
        return snapshot.global().getSpark();
    }

    public GlobalConfiguration.Settings getSettings() {
        return snapshot.global().getSettings();
    }

    public GlobalConfiguration.Network getNetwork() {
        return snapshot.global().getNetwork();
    }

    public GlobalConfiguration.LevelStorage getLevelStorage() {
        return snapshot.global().getLevelStorage();
    }

    public GlobalConfiguration.ChunkGeneration getChunkGeneration() {
        return snapshot.global().getChunkGeneration();
    }

    public GlobalConfiguration.ChunkSystem getChunkSystem() {
        return snapshot.global().getChunkSystem();
    }

    public GlobalConfiguration.Player getPlayer() {
        return snapshot.global().getPlayer();
    }

    public Map<String, LevelDefinition> getLevels() {
        return snapshot.levels();
    }

    public GlobalConfiguration.TicksPer getTicksPer() {
        return snapshot.global().getTicksPer();
    }

    public GlobalConfiguration.Debug getDebug() {
        return snapshot.global().getDebug();
    }

    public GlobalConfiguration.Movement getMovement() {
        return snapshot.global().getMovement();
    }

    public GlobalConfiguration.Interaction getInteraction() {
        return snapshot.global().getInteraction();
    }

    public ObjectNode diagnosticSettings() {
        return snapshot.global().getRootNode();
    }

    private synchronized void updateProperties(String key, Object value) {
        Snapshot current = snapshot;
        DedicatedServerProperties replacement;
        try {
            replacement = current.properties().replacing(key, value);
        } catch (IllegalArgumentException failure) {
            throw new ConfigurationValidationException(propertiesPath,
                    List.of(new ConfigurationProblem(key, value, failure.getMessage())));
        }
        SettingsValidation.validate(propertiesPath, replacement);
        saveProperties(replacement);
        snapshot = new Snapshot(replacement, current.unknownPropertyKeys(), current.global(), current.defaults(), current.levels(), current.runtimeSettings());
    }

    private void saveProperties(DedicatedServerProperties values) {
        try {
            Properties persisted = readPropertyFile(this.propertiesPath);
            persisted.putAll(ServerConfigurationMappers.PROPERTIES.writeValueAsProperties(values));

            StringWriter output = new StringWriter();
            persisted.store(output, null);
            AtomicFiles.write(this.propertiesPath, output.toString());
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to save server properties: " + propertiesPath, e);
        }
    }

    private static Snapshot readSnapshot(ServerFileLayout layout, Map<String, String> propertyOverrides, boolean create, Set<String> additionalLevels) {
        Path propertiesPath = layout.properties();
        if (!create && !Files.exists(propertiesPath)) {
            throw new ConfigurationValidationException(propertiesPath, List.of(new ConfigurationProblem("<document>", null, "must exist before reloading")));
        }

        LoadedProperties loadedProperties = readProperties(propertiesPath, propertyOverrides);
        DedicatedServerProperties properties = loadedProperties.values();
        SettingsValidation.validate(propertiesPath, properties);
        requireNamedValues(propertiesPath, properties);

        try {
            Path globalFile = layout.global();
            ConfigurationTemplates.ensure(globalFile, "cloudburst-global.yml", "en_US", create);
            GlobalConfiguration global = GlobalConfiguration.fromFile(globalFile);
            requirePrimaryLevel(propertiesPath, properties, global.getLevels());

            String language = global.getSettings().language();
            Configuration defaults = LevelConfigurationFiles.defaults(layout.levelDefaults(), language, create);
            LevelConfiguration resolvedDefaults = LevelConfigurationFiles.resolve(layout.levelDefaults(), defaults);
            Map<String, LevelDefinition> levels = new LinkedHashMap<>();
            Map<String, LevelConfiguration> runtimeSettings = new LinkedHashMap<>();

            for (Map.Entry<String, LevelDefinition> entry : global.getLevels().entrySet()) {
                LevelConfiguration settings = LevelConfigurationFiles.level(layout.level(entry.getKey()), defaults);
                levels.put(entry.getKey(), entry.getValue());
                runtimeSettings.put(entry.getKey(), settings);
            }

            for (String name : additionalLevels) {
                if (!runtimeSettings.containsKey(name)) {
                    runtimeSettings.put(name, LevelConfigurationFiles.level(layout.level(name), defaults));
                }
            }

            return new Snapshot(properties, loadedProperties.unknownKeys(), global, resolvedDefaults, Map.copyOf(levels), Map.copyOf(runtimeSettings));
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read server settings in " + layout.directory(), e);
        }
    }

    private static LoadedProperties readProperties(Path path, Map<String, String> overrides) {
        try {
            Properties values = readPropertyFile(path);
            List<String> unknownKeys = values.stringPropertyNames().stream()
                    .filter(key -> !PROPERTY_KEYS.contains(key))
                    .sorted()
                    .toList();
            unknownKeys.forEach(values::remove);
            values.putAll(overrides);
            DedicatedServerProperties properties = values.isEmpty()
                    ? DedicatedServerProperties.defaults()
                    : ServerConfigurationMappers.PROPERTIES.readPropertiesAs(values, DedicatedServerProperties.class);
            return new LoadedProperties(properties, unknownKeys);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read server properties: " + path, e);
        } catch (RuntimeException e) {
            throw SettingsValidation.mappingFailure(path, e);
        }
    }

    private static Properties readPropertyFile(Path path) throws IOException {
        Properties values = new Properties();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                values.load(reader);
            }
        }
        return values;
    }

    private static void requirePrimaryLevel(Path propertiesPath, DedicatedServerProperties properties, Map<String, LevelDefinition> levels) {
        String name = properties.levelName();
        LevelDefinition primary = levels.get(name);
        if (primary == null || primary.getDimension() != LevelDimension.OVERWORLD) {
            throw new ConfigurationValidationException(propertiesPath, List.of(new ConfigurationProblem("level-name", name, "must name a configured Overworld level")));
        }
    }

    private static void requireNamedValues(Path propertiesPath, DedicatedServerProperties properties) {
        List<ConfigurationProblem> problems = new ArrayList<>();
        if (SettingNames.byName(GameMode.class, properties.gamemode()) == null) {
            problems.add(new ConfigurationProblem("gamemode", properties.gamemode(), "must name a game mode"));
        }

        if (SettingNames.byName(Difficulty.class, properties.difficulty()) == null) {
            problems.add(new ConfigurationProblem("difficulty", properties.difficulty(), "must be one of peaceful, easy, normal or hard"));
        }

        if (!problems.isEmpty()) {
            throw new ConfigurationValidationException(propertiesPath, problems);
        }
    }


    private void requireReloadable(Snapshot current, Snapshot replacement) {
        List<ConfigurationProblem> problems = new ArrayList<>();
        if (!Objects.equals(current.properties(), replacement.properties())) {
            Map<?, ?> before = ServerConfigurationMappers.SETTINGS.convertValue(current.properties(), Map.class);
            Map<?, ?> after = ServerConfigurationMappers.SETTINGS.convertValue(replacement.properties(), Map.class);

            for (Map.Entry<?, ?> entry : after.entrySet()) {
                if (!Objects.equals(before.get(entry.getKey()), entry.getValue())) {
                    String path = entry.getKey().toString().replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
                    problems.add(new ConfigurationProblem(path, entry.getValue(), "requires a server restart"));
                }
            }

            throw new ConfigurationValidationException(propertiesPath, problems);
        }

        GlobalConfiguration before = current.global();
        GlobalConfiguration after = replacement.global();
        checkRestart(problems, "settings", before.getSettings(), after.getSettings());
        checkRestart(problems, "network", before.getNetwork(), after.getNetwork());
        checkRestart(problems, "level-storage", before.getLevelStorage(), after.getLevelStorage());
        checkRestart(problems, "chunk-generation", before.getChunkGeneration(), after.getChunkGeneration());
        checkRestart(problems, "chunk-system", before.getChunkSystem(), after.getChunkSystem());
        checkRestart(problems, "player", before.getPlayer(), after.getPlayer());
        checkRestart(problems, "spark", before.getSpark(), after.getSpark());
        checkRestart(problems, "ticks-per", before.getTicksPer(), after.getTicksPer());
        checkRestart(problems, "debug", before.getDebug(), after.getDebug());
        checkRestart(problems, "levels", before.getLevels(), after.getLevels());
        checkRestart(problems, "movement.rewind-history-size", before.getMovement().getRewindHistorySize(), after.getMovement().getRewindHistorySize());

        if (!problems.isEmpty()) {
            throw new ConfigurationValidationException(layout.global(), problems);
        }
    }

    private static void checkRestart(List<ConfigurationProblem> problems, String path, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            problems.add(new ConfigurationProblem(path, after, "requires a server restart"));
        }
    }

    private record LoadedProperties(DedicatedServerProperties values, List<String> unknownKeys) {
    }

    private record Snapshot(DedicatedServerProperties properties, List<String> unknownPropertyKeys, GlobalConfiguration global,
                            LevelConfiguration defaults, Map<String, LevelDefinition> levels,
                            Map<String, LevelConfiguration> runtimeSettings) {
    }
}
