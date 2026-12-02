package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentType;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.command.argument.resolver.PlayerSelectorResolver;
import org.cloudburstmc.server.command.CommandUsageException;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class XpCommandTest {

    @Test
    void explicitEmptySelectorsSucceedForPointsAndBothLevelSuffixCases() throws CommandSyntaxException {
        AtomicInteger resolutions = new AtomicInteger();
        CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(resolutions);
        CommandSourceStack source = console();
        XpCommand command = new XpCommand();

        for (String input : List.of("xp 0 @a", "xp 2147483647 @a", "xp -2147483648L @a", "xp +12l @a", "xp 0L @a")) {
            assertEquals(1, command.execute(context(dispatcher, source, input)), input);
        }

        assertEquals(5, resolutions.get());
    }

    @Test
    void consoleRequiresAnExplicitTargetForPointsAndLevels() {
        CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(new AtomicInteger());
        CommandSourceStack source = console();
        XpCommand command = new XpCommand();

        assertThrows(CommandUsageException.class, () -> command.execute(context(dispatcher, source, "xp 12")));
        assertThrows(CommandUsageException.class, () -> command.execute(context(dispatcher, source, "xp -2L")));
    }

    @Test
    void brigadierDoesNotAcceptNegativeOrOverflowingPointGrants() {
        CommandDispatcher<CommandSourceStack> dispatcher = dispatcher(new AtomicInteger());
        CommandSourceStack source = console();

        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("xp -1 @a", source));
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("xp 2147483648 @a", source));
    }

    private static CommandContext<CommandSourceStack> context(CommandDispatcher<CommandSourceStack> dispatcher,
                                                             CommandSourceStack source, String input) {
        ParseResults<CommandSourceStack> parsed = dispatcher.parse(input, source);
        assertFalse(parsed.getReader().canRead(), input);
        return parsed.getContext().build(input);
    }

    private static CommandDispatcher<CommandSourceStack> dispatcher(AtomicInteger resolutions) {
        CommandArgumentType<?> players = InterfaceProxy.create(CommandArgumentType.class, (_, method, arguments) -> {
            if (method.getName().equals("parse")) {
                StringReader reader = (StringReader) arguments[0];
                int start = reader.getCursor();
                while (reader.canRead() && reader.peek() != ' ') {
                    reader.skip();
                }

                assertEquals("@a", reader.getString().substring(start, reader.getCursor()));
                return (PlayerSelectorResolver) _ -> {
                    resolutions.incrementAndGet();
                    return List.of();
                };
            }

            throw new AssertionError("Unexpected selector argument access: " + method);
        });
        CommandArguments arguments = InterfaceProxy.create(CommandArguments.class, Map.of("players", players));
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("xp");
        new XpCommand().configure(builder, "xp", arguments);
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(builder);
        return dispatcher;
    }

    private static CommandSourceStack console() {
        CommandSender sender = InterfaceProxy.create(CommandSender.class, (_, method, _) -> {
            throw new AssertionError("Unexpected console access: " + method);
        });
        return InterfaceProxy.create(CommandSourceStack.class, Map.of("sender", sender));
    }
}
