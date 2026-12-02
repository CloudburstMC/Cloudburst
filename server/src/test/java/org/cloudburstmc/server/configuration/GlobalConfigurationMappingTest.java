package org.cloudburstmc.server.configuration;

import org.cloudburstmc.server.configuration.type.SignalingMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GlobalConfigurationMappingTest {

    @Test
    void readsExternalSignalingWithoutExposingCredentialsInSettingsDiagnostics(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("cloudburst-global.yml");
        Files.writeString(file, """
                network:
                  signaling-mode: both
                  builtin:
                    media-port: 19132
                    tls-password: test-keystore-password
                    forwarded-for-proxies: [192.0.2.0/24]
                  nxs:
                    endpoint: https://provider.example
                    token: test-provider-token
                    media-port: 19133
                    advertised-addresses: ['203.0.113.10:19133']
                    assisted-joins: true
                """);

        GlobalConfiguration.Network network = GlobalConfiguration.fromFile(file).getNetwork();
        assertEquals(SignalingMode.BOTH, network.getSignalingMode());
        assertEquals(19132, network.getBuiltin().getMediaPort());
        assertEquals(19133, network.getNxs().getMediaPort());
        assertEquals(List.of("192.0.2.0/24"), network.getBuiltin().getForwardedForProxies());
        assertEquals(List.of("203.0.113.10:19133"), network.getNxs().getAdvertisedAddresses());
        assertTrue(network.getNxs().isAssistedJoins());
        assertFalse(network.toString().contains("test-provider-token"));
        assertFalse(network.toString().contains("test-keystore-password"));
    }

    @Test
    void partialImmutableSectionsKeepUnspecifiedDefaultsAndRoundTrip() throws Exception {
        GlobalConfiguration settings = ServerConfigurationMappers.SETTINGS.readValue("""
                settings:
                  language: fr_FR
                  force-language: true
                player:
                  user-cache-size: 12
                  save-player-data: false
                """, GlobalConfiguration.class);

        assertEquals("fr_FR", settings.getSettings().language());
        assertTrue(settings.getSettings().forceLanguage());
        assertEquals("Server closed", settings.getSettings().shutdownMessage());
        assertTrue(settings.getSettings().deprecatedVerbose());
        assertFalse(settings.getSettings().upnp());
        assertEquals(12, settings.getPlayer().userCacheSize());
        assertFalse(settings.getPlayer().savePlayerData());
        assertFalse(settings.getPlayer().saveUserCacheOnStopOnly());
        assertEquals(30, settings.getPlayer().skinChangeCooldown());

        String yaml = ServerConfigurationMappers.SETTINGS.writeValueAsString(settings);
        GlobalConfiguration restored = ServerConfigurationMappers.SETTINGS.readValue(yaml, GlobalConfiguration.class);
        assertEquals(settings, restored);
        assertEquals(settings.getPlayer(), restored.getPlayer());
        assertEquals(settings.getSettings(), restored.getSettings());
    }

    @Test
    void emptyAndOmittedSectionsUseTheSameDefaults() throws Exception {
        GlobalConfiguration omitted = ServerConfigurationMappers.SETTINGS.readValue("{}", GlobalConfiguration.class);
        GlobalConfiguration empty = ServerConfigurationMappers.SETTINGS.readValue("settings: {}\nplayer: {}\n", GlobalConfiguration.class);
        assertEquals(GlobalConfiguration.Settings.defaults(), omitted.getSettings());
        assertEquals(omitted.getSettings(), empty.getSettings());
        assertEquals(GlobalConfiguration.Player.defaults(), omitted.getPlayer());
        assertEquals(omitted.getPlayer(), empty.getPlayer());
    }

    @Test
    void immutableSectionsRejectUnknownKeysNullsAndWrongTypes() {
        for (String yaml : List.of(
                "player: {skin-change-cooldown: 0.5}",
                "player: {skin-change-cooldown: '30'}",
                "player: {save-player-data: 'false'}",
                "settings: {force-language: null}",
                "settings: {language: 42}",
                "settings: {langauge: en_US}")) {
            assertThrows(RuntimeException.class,
                    () -> ServerConfigurationMappers.SETTINGS.readValue(yaml, GlobalConfiguration.class), yaml);
        }
    }
}
