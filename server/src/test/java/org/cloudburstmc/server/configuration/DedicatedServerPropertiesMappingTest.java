package org.cloudburstmc.server.configuration;

import org.cloudburstmc.server.ServerFileLayout;
import org.cloudburstmc.server.configuration.validation.ConfigurationValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class DedicatedServerPropertiesMappingTest {
    @Test
    void propertiesTokensAllowWhitespaceWithoutTrimmingMessageText() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("server-port", " 19133 ");
        properties.setProperty("online-mode", " FALSE ");
        properties.setProperty("max-tick-time", " 60001 ");
        properties.setProperty("motd", " welcome ");

        DedicatedServerProperties values = ServerConfigurationMappers.PROPERTIES.readPropertiesAs(
                properties, DedicatedServerProperties.class);
        assertEquals(19133, values.serverPort());
        assertFalse(values.onlineMode());
        assertEquals(60001, values.maxTickTime());
        assertEquals(" welcome ", values.motd());
    }

    @Test
    void partialPropertiesPreserveDefaultsAndLiteralTextThroughSerialization() throws Exception {
        DedicatedServerProperties values = ServerConfigurationMappers.PROPERTIES.readValue("""
                motd=Hello=world
                max-players=45
                online-mode=false
                max-tick-time=9223372036854775807
                """, DedicatedServerProperties.class);

        assertEquals("Hello=world", values.motd());
        assertEquals(45, values.maxPlayers());
        assertFalse(values.onlineMode());
        assertEquals(Long.MAX_VALUE, values.maxTickTime());
        assertEquals("world", values.levelName());
        assertEquals(19132, values.serverPort());
        assertEquals(10, values.simulationDistance());
        String encoded = ServerConfigurationMappers.PROPERTIES.writeValueAsString(values);
        assertEquals(values, ServerConfigurationMappers.PROPERTIES.readValue(encoded, DedicatedServerProperties.class));
    }

    @Test
    void aReplacementDoesNotModifyAnAlreadyPublishedSnapshot() {
        DedicatedServerProperties initial = DedicatedServerProperties.defaults();
        DedicatedServerProperties changed = initial.replacing("max-players", 64);
        assertEquals(20, initial.maxPlayers());
        assertEquals(64, changed.maxPlayers());
        assertEquals(initial.motd(), changed.motd());
        assertThrows(IllegalArgumentException.class, () -> initial.replacing("max-players", "64"));
        assertThrows(IllegalArgumentException.class, () -> initial.replacing("max-playerz", 64));
    }

    @Test
    void ignoresUnknownFileKeysWithoutDroppingThemOnSave(@TempDir Path directory) throws Exception {
        ServerFileLayout layout = new ServerFileLayout(directory, directory.resolve("worlds"));
        Files.writeString(layout.properties(), """
                query=true
                max-players=45
                panel.extra=value
                """);

        ServerConfigurations settings = ServerConfigurations.load(layout, Map.of());

        assertEquals(List.of("panel.extra", "query"), settings.getUnknownPropertyKeys());
        assertEquals(45, settings.getMaxPlayers());
        Properties saved = readProperties(layout.properties());
        assertEquals("true", saved.getProperty("query"));
        assertEquals("value", saved.getProperty("panel.extra"));

        Files.writeString(layout.properties(), Files.readString(layout.properties()) + "panel.extra=new\\ value\n");
        settings.setMaxPlayers(50);

        Properties updated = readProperties(layout.properties());
        assertEquals("50", updated.getProperty("max-players"));
        assertEquals("true", updated.getProperty("query"));
        assertEquals("new value", updated.getProperty("panel.extra"));
    }

    @Test
    void reloadReportsNewUnknownFileKeys(@TempDir Path directory) throws Exception {
        ServerFileLayout layout = new ServerFileLayout(directory, directory.resolve("worlds"));
        ServerConfigurations settings = ServerConfigurations.load(layout, Map.of());
        assertTrue(settings.getUnknownPropertyKeys().isEmpty());

        Files.writeString(layout.properties(), "\nquery=true\n", StandardOpenOption.APPEND);

        settings.reload();

        assertEquals(List.of("query"), settings.getUnknownPropertyKeys());
    }

    @Test
    void stillRejectsInvalidKnownValuesAndUnknownOverrides(@TempDir Path directory) throws Exception {
        ServerFileLayout layout = new ServerFileLayout(directory, directory.resolve("worlds"));
        Files.writeString(layout.properties(), "query=true\nmax-players=invalid\n");

        assertThrows(ConfigurationValidationException.class, () -> ServerConfigurations.load(layout, Map.of()));

        Files.writeString(layout.properties(), "max-players=45\n");
        assertThrows(ConfigurationValidationException.class,
                () -> ServerConfigurations.load(layout, Map.of("max-playerz", "50")));
    }

    @Test
    void invalidUpdatesDoNotChangeLiveSettingsOrPersistedProperties(@TempDir Path directory) throws Exception {
        ServerFileLayout layout = new ServerFileLayout(directory, directory.resolve("worlds"));
        ServerConfigurations settings = ServerConfigurations.load(layout, Map.of());
        String before = Files.readString(layout.properties());

        assertThrows(ConfigurationValidationException.class, () -> settings.setMaxPlayers(0));
        ConfigurationValidationException nullValue = assertThrows(ConfigurationValidationException.class,
                () -> settings.setMotd(null));
        assertEquals("motd", nullValue.getProblems().getFirst().path());
        assertNull(nullValue.getProblems().getFirst().value());
        assertEquals(20, settings.getMaxPlayers());
        assertEquals(before, Files.readString(layout.properties()));

        settings.setMaxPlayers(33);
        DedicatedServerProperties persisted = ServerConfigurationMappers.PROPERTIES.readValue(
                Files.readString(layout.properties()), DedicatedServerProperties.class);
        assertEquals(33, settings.getMaxPlayers());
        assertEquals(33, persisted.maxPlayers());
    }

    private static Properties readProperties(Path file) throws Exception {
        Properties values = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            values.load(reader);
        }
        return values;
    }
}
