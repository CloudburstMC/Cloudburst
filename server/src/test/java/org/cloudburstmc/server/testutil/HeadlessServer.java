package org.cloudburstmc.server.testutil;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.configuration.ConfigurationTemplates;
import org.cloudburstmc.server.level.CloudLevel;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * A server booted without a network, console or plugins, with a single empty level. Only one
 * server can run in a process. It shares the registries with every other test, so the test
 * types are registered before the server closes them.
 */
@UtilityClass
public class HeadlessServer {

    private static final String LEVEL_NAME = "world";
    private static final String LANGUAGE = "en_US";

    private static CloudServer server;

    /**
     * Returns the server, booting it on first use.
     *
     * @return the server
     */
    public static synchronized CloudServer get() {
        if (server == null) {
            server = boot();
        }

        return server;
    }

    /**
     * Returns the empty level of the server.
     *
     * @return the level
     */
    public static CloudLevel level() {
        return (CloudLevel) get().getDefaultLevel();
    }

    private static CloudServer boot() {
        PersistenceFixtures.ensureInitialized();
        try {
            Path directory = Files.createTempDirectory("cloudburst-headless");
            Path plugins = Files.createDirectories(directory.resolve("plugins"));
            Files.createDirectories(plugins.resolve("bStats"));
            Files.writeString(plugins.resolve("bStats").resolve("config.yml"), "enabled: false\n", StandardCharsets.UTF_8);
            Files.createDirectories(directory.resolve("config"));
            Files.writeString(directory.resolve("config").resolve("cloudburst-global.yml"), globalConfiguration(), StandardCharsets.UTF_8);

            CloudServer booted = new CloudServer(directory, plugins, directory.resolve("worlds"), Map.of(), LANGUAGE);
            TestChunkGenerators.register(booted.getGeneratorRegistry());
            if (!booted.initialize()) {
                throw new IllegalStateException("The headless server has no default level");
            }

            return booted;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String globalConfiguration() throws IOException {
        String template = ConfigurationTemplates.render("cloudburst-global.yml", LANGUAGE).replace("\r\n", "\n");
        String spark = "spark:\n  enabled: true\n";
        int levels = template.indexOf("\nlevels:\n");
        if (!template.contains(spark) || levels < 0) {
            throw new IllegalStateException("The global configuration template changed its spark or levels section");
        }

        return template.substring(0, levels).replace(spark, "spark:\n  enabled: false\n")
                + "\nlevels:\n"
                + "  " + LEVEL_NAME + ":\n"
                + "    dimension: overworld\n"
                + "    generator: minecraft:void\n";
    }
}
