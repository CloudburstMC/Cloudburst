package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginManager;
import org.cloudburstmc.server.network.ProtocolInfo;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class VersionCommandTest {

    @Test
    void parsesTheWholePluginNameAndSendsOneCapturedReportInOrderForEveryAlias() throws Exception {
        VersionCommand command = new VersionCommand();
        assertEquals(List.of("ver", "about"), List.copyOf(command.getAliases()));
        PluginContainer plugin = PluginVersionReportTest.plugin("My Plugin", Optional.of("Description"),
                Optional.of("https://example.test"), List.of("First", "Second"));
        PluginManager manager = InterfaceProxy.create(PluginManager.class, (_, method, values) -> {
            assertEquals("getPlugin", method.getName());
            assertEquals("My Plugin", values[0]);
            return Optional.of(plugin);
        });
        Server server = InterfaceProxy.create(Server.class, Map.of("getPluginManager", manager));
        List<Component> expected = new PluginVersionReport("My Plugin", "1", Optional.of("Description"),
                Optional.of("https://example.test"), List.of("First", "Second")).messages();

        for (String label : List.of("version", "ver", "about")) {
            List<Component> messages = new ArrayList<>();
            assertEquals(1, dispatcher(command, label).execute(label + " My Plugin", source(server, messages)));
            assertEquals(expected, messages, label);
        }
    }

    @Test
    void absentPluginRetainsTheExistingTranslatedResponse() throws Exception {
        PluginManager manager = InterfaceProxy.create(PluginManager.class,
                Map.of("getPlugin", Optional.empty(), "getAllPlugins", List.of()));
        Server server = InterfaceProxy.create(Server.class, Map.of("getPluginManager", manager));
        List<Component> messages = new ArrayList<>();

        assertEquals(1, dispatcher(new VersionCommand(), "version").execute("version missing", source(server, messages)));
        assertEquals(List.of(Component.translatable("cloudburst.command.version.noSuchPlugin")), messages);
    }

    @Test
    void noArgumentModeRetainsServerInformationAndNeverQueriesPlugins() throws Exception {
        Server server = InterfaceProxy.create(Server.class, (_, method, _) -> switch (method.getName()) {
            case "getName" -> "Cloudburst";
            case "getImplementationVersion" -> "implementation";
            case "getApiVersion" -> "api";
            case "getVersion" -> "bedrock";
            default -> throw new AssertionError("Server information must not query plugins: " + method);
        });
        List<Component> messages = new ArrayList<>();

        assertEquals(1, dispatcher(new VersionCommand(), "version").execute("version", source(server, messages)));
        assertEquals(List.of(Component.translatable("cloudburst.server.info.extended", Component.text("Cloudburst"),
                Component.text("implementation"), Component.text("api"), Component.text("bedrock"),
                Component.text(ProtocolInfo.getDefaultProtocolVersion()))), messages);
    }

    private static CommandDispatcher<CommandSourceStack> dispatcher(VersionCommand command, String label) {
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(label);
        command.configure(builder, label, InterfaceProxy.create(CommandArguments.class));
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(builder);
        return dispatcher;
    }

    private static CommandSourceStack source(Server server, List<Component> messages) {
        CommandSender sender = InterfaceProxy.create(CommandSender.class, (_, method, values) -> switch (method.getName()) {
            case "getServer" -> server;
            case "sendMessage" -> {
                assertInstanceOf(Component.class, values[0]);
                messages.add((Component) values[0]);
                yield null;
            }
            default -> throw new AssertionError("Unexpected sender access: " + method);
        });
        return InterfaceProxy.create(CommandSourceStack.class, Map.of("sender", sender));
    }
}
