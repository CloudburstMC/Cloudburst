package org.cloudburstmc.server.configuration;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.cloudburstmc.server.configuration.validation.SettingConstraint;

import java.util.Map;

/**
 * The values from server.properties. Updates are validated before they replace these values.
 */
public record DedicatedServerProperties(
        String motd,
        String subMotd,
        String serverIp,
        @SettingConstraint(min = 1, max = 65535) int serverPort,
        boolean onlineMode,
        @SettingConstraint(min = 1) int maxPlayers,
        @SettingConstraint(min = 1) int viewDistance,
        @SettingConstraint(min = 1) int simulationDistance,
        boolean whitelist,
        boolean enforceWhitelist,
        @SettingConstraint(nonBlank = true) String levelName,
        @SettingConstraint(nonBlank = true) String gamemode,
        boolean forceGamemode,
        @SettingConstraint(nonBlank = true) String difficulty,
        boolean hardcore,
        @SettingConstraint(min = 0) int spawnProtection,
        @SettingConstraint(min = 0, max = 4) int opPermissionLevel,
        boolean allowFlight,
        boolean requireResourcePack,
        @SettingConstraint(min = 0) int playerIdleTimeout,
        @SettingConstraint(min = 0, max = 65535) int networkCompressionThreshold,
        @SettingConstraint(min = 0) int rateLimit,
        boolean logIps,
        long maxTickTime) {

    public static DedicatedServerProperties defaults() {
        return new DedicatedServerProperties(
                "A Cloudburst Powered Server", "https://cloudburstmc.org", "", 19132, true, 20, 10, 10, false, false, "world", "survival", false, "easy", false, 16, 4, false, false, 0, 1, 0, true, 60000);
    }

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static DedicatedServerProperties read(Map<String, Object> values) {
        return RecordSettings.decode(DedicatedServerProperties.class, values, defaults(), true);
    }

    DedicatedServerProperties replacing(String key, Object value) {
        return RecordSettings.replacing(this, key, value);
    }
}
