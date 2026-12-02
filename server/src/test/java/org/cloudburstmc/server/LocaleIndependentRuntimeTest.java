package org.cloudburstmc.server;

import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.util.SemVersion;
import org.cloudburstmc.server.configuration.ServerConfigurationMappers;
import org.cloudburstmc.server.level.generator.standard.misc.IntRange;
import org.cloudburstmc.server.level.generator.standard.population.tree.TreePopulator;
import org.cloudburstmc.server.registry.CloudGameRuleRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

@Isolated("Changes the JVM default locale to verify runtime independence")
class LocaleIndependentRuntimeTest {

    @Test
    void turkishHostCanResolveGameRulesAndReadTreeConfiguration() {
        withDefaultLocale(Locale.forLanguageTag("tr-TR"), () -> {
            assertSame(GameRules.DO_FIRE_TICK, CloudGameRuleRegistry.get().fromString("DOFIRETICK"));
            assertSame(GameRules.DO_IMMEDIATE_RESPAWN, CloudGameRuleRegistry.get().fromString("DOIMMEDIATERESPAWN"));
            assertDoesNotThrow(() -> ServerConfigurationMappers.SETTINGS.readValue("type: birch", TreePopulator.class));
        });
    }

    @Test
    void serializedVersionAndRangeKeepAsciiDigitsOnArabicHost() {
        withDefaultLocale(Locale.forLanguageTag("ar-EG"), () -> {
            assertEquals("1.12.30", new SemVersion(1, 12, 30).toString());
            assertEquals("(10-20)", new IntRange(10, 20).toString());
        });
    }

    private static void withDefaultLocale(Locale locale, Runnable action) {
        Locale previous = Locale.getDefault();
        Locale previousDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        Locale previousFormat = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(locale);
            action.run();
        } finally {
            Locale.setDefault(previous);
            Locale.setDefault(Locale.Category.DISPLAY, previousDisplay);
            Locale.setDefault(Locale.Category.FORMAT, previousFormat);
        }
    }
}
