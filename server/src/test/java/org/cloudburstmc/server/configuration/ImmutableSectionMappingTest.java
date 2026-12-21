package org.cloudburstmc.server.configuration;

import org.cloudburstmc.server.configuration.validation.ConfigurationValidationException;
import org.cloudburstmc.server.configuration.validation.SettingsValidation;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ImmutableSectionMappingTest {

    @Test
    void globalSchedulingStorageAndDiagnosticsKeepPartialDefaultsAndRoundTrip() throws Exception {
        GlobalConfiguration values = ServerConfigurationMappers.SETTINGS.readValue("""
                ticks-per:
                  autosave: 0
                level-storage:
                  default-format: example:storage
                debug:
                  ignored-packets: [TextPacket]
                  commands: true
                """, GlobalConfiguration.class);

        assertEquals(0, values.getTicksPer().autosave());
        assertEquals(400, values.getTicksPer().animalSpawns());
        assertEquals(1, values.getTicksPer().monsterSpawns());
        assertEquals(900, values.getTicksPer().cacheCleanup());
        assertEquals("example:storage", values.getLevelStorage().defaultFormat());
        assertEquals(List.of("TextPacket"), values.getDebug().ignoredPackets());
        assertTrue(values.getDebug().commands());
        assertTrue(values.getDebug().uncaughtExceptionReports());

        GlobalConfiguration copy = ServerConfigurationMappers.SETTINGS.readValue(
                ServerConfigurationMappers.SETTINGS.writeValueAsString(values), GlobalConfiguration.class);
        assertEquals(values.getTicksPer(), copy.getTicksPer());
        assertEquals(values.getLevelStorage(), copy.getLevelStorage());
        assertEquals(values.getDebug(), copy.getDebug());
    }

    @Test
    void diagnosticPacketNamesCannotBeMutatedThroughEitherListReference() {
        List<String> source = new ArrayList<>(List.of("TextPacket"));
        GlobalConfiguration.Debug settings = new GlobalConfiguration.Debug(source, true, false);
        source.add("PlayerSkinPacket");
        assertEquals(List.of("TextPacket"), settings.ignoredPackets());
        assertThrows(UnsupportedOperationException.class, () -> settings.ignoredPackets().clear());
    }

    @Test
    void levelSectionOverridesKeepAllUnspecifiedBehaviorAndRoundTrip() throws Exception {
        LevelConfiguration values = ServerConfigurationMappers.SETTINGS.readValue("""
                chunk-ticking:
                  per-tick: 0
                chunk-sending:
                  cache-chunks: true
                spawn-limits:
                  animals: 0
                """, LevelConfiguration.class);

        assertEquals(0, values.getChunkTicking().perTick());
        assertFalse(values.getChunkTicking().clearTickList());
        assertFalse(values.getChunkTicking().lightUpdates());
        assertEquals(4, values.getChunkSending().perTick());
        assertEquals(56, values.getChunkSending().arrivalChunks());
        assertTrue(values.getChunkSending().cacheChunks());
        assertEquals(new LevelConfiguration.SpawnLimits(70, 0, 5, 15), values.getSpawnLimits());

        LevelConfiguration copy = ServerConfigurationMappers.SETTINGS.readValue(
                ServerConfigurationMappers.SETTINGS.writeValueAsString(values), LevelConfiguration.class);
        assertEquals(values, copy);
    }

    @Test
    void tickingSectionKeepsDefaultsAndRoundTripsIndependentOverrides() throws Exception {
        for (String yaml : List.of("{}", "unsupported-settings: {}", "unsupported-settings: {ticking: {}}")) {
            LevelConfiguration.Ticking ticking = ServerConfigurationMappers.SETTINGS.readValue(yaml, LevelConfiguration.class)
                    .getUnsupportedSettings().ticking();
            assertTrue(ticking.isChunks(), yaml);
            assertTrue(ticking.isBlockEntities(), yaml);
            assertTrue(ticking.isDragonFight(), yaml);
        }

        LevelConfiguration values = ServerConfigurationMappers.SETTINGS.readValue("""
                unsupported-settings:
                  ticking:
                    chunks: false
                    dragon-fight: false
                """, LevelConfiguration.class);
        LevelConfiguration.Ticking ticking = values.getUnsupportedSettings().ticking();
        assertFalse(ticking.isChunks());
        assertTrue(ticking.isBlockEntities());
        assertFalse(ticking.isDragonFight());

        LevelConfiguration copy = ServerConfigurationMappers.SETTINGS.readValue(
                ServerConfigurationMappers.SETTINGS.writeValueAsString(values), LevelConfiguration.class);
        assertEquals(values, copy);
        assertNotSame(ticking, copy.getUnsupportedSettings().ticking());
    }

    @Test
    void tickingSectionRejectsNullUnknownAndInvalidValues() {
        for (String yaml : List.of(
                "unsupported-settings: {ticking: null}",
                "unsupported-settings: {unknown: {}}",
                "unsupported-settings: {ticking: {}, unknown: {}}",
                "unsupported-settings: {ticking: {unknown: false}}",
                "unsupported-settings: {ticking: {chunks: null}}",
                "unsupported-settings: {ticking: {block-entities: 1}}")) {
            assertThrows(RuntimeException.class,
                    () -> ServerConfigurationMappers.SETTINGS.readValue(yaml, LevelConfiguration.class), yaml);
        }
    }

    @Test
    void immutableFieldsStillReportTheirExactValidationPaths() throws Exception {
        GlobalConfiguration global = ServerConfigurationMappers.SETTINGS.readValue(
                "ticks-per: {cache-cleanup: 0}", GlobalConfiguration.class);
        ConfigurationValidationException scheduling = assertThrows(ConfigurationValidationException.class,
                () -> SettingsValidation.validate(Path.of("global.yml"), global));
        assertEquals("ticks-per.cache-cleanup", scheduling.getProblems().getFirst().path());

        LevelConfiguration level = ServerConfigurationMappers.SETTINGS.readValue(
                "spawn-limits: {water-animals: -1}", LevelConfiguration.class);
        ConfigurationValidationException spawning = assertThrows(ConfigurationValidationException.class,
                () -> SettingsValidation.validate(Path.of("level.yml"), level));
        assertEquals("spawn-limits.water-animals", spawning.getProblems().getFirst().path());
    }
}
