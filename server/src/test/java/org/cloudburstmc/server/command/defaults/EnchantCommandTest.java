package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentType;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.command.argument.resolver.PlayerSelectorResolver;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EnchantCommandTest {

    @Test
    void emptySelectionReturnsBeforeMissingEnchantmentLookupAndLevelValidation() throws CommandSyntaxException {
        CommandDispatcher<CommandSourceStack> dispatcher = dispatcher();
        CommandSourceStack source = console();
        EnchantCommand command = new EnchantCommand();

        for (String input : List.of("enchant @a", "enchant @a sharpness", "enchant @a sharpness 6")) {
            ParseResults<CommandSourceStack> parsed = dispatcher.parse(input, source);
            assertFalse(parsed.getReader().canRead(), input);
            assertEquals(1, command.execute(parsed.getContext().build(input)), input);
        }
    }

    @Test
    void brigadierRequiresPositiveIntegerLevelsAndPreservesTheOptionalLevel() throws CommandSyntaxException {
        CommandDispatcher<CommandSourceStack> dispatcher = dispatcher();
        CommandSourceStack source = console();

        assertEquals(1, dispatcher.execute("enchant @a sharpness", source));
        assertEquals(1, dispatcher.execute("enchant @a sharpness 1", source));
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("enchant @a sharpness 0", source));
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("enchant @a sharpness -1", source));
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("enchant @a sharpness 2147483648", source));
    }

    private static CommandDispatcher<CommandSourceStack> dispatcher() {
        CommandArgumentType<?> players = InterfaceProxy.create(CommandArgumentType.class, (_, method, values) -> {
            if (method.getName().equals("parse")) {
                StringReader reader = (StringReader) values[0];
                int start = reader.getCursor();
                while (reader.canRead() && reader.peek() != ' ') {
                    reader.skip();
                }

                assertEquals("@a", reader.getString().substring(start, reader.getCursor()));
                return (PlayerSelectorResolver) _ -> List.of();
            }

            throw new AssertionError("Unexpected selector access: " + method);
        });
        CommandArgumentType<?> enchantment = InterfaceProxy.create(CommandArgumentType.class, (_, method, values) -> {
            if (method.getName().equals("parse")) {
                assertEquals("sharpness", ((StringReader) values[0]).readUnquotedString());
                return EnchantmentTypes.SHARPNESS;
            }

            throw new AssertionError("Unexpected enchantment access: " + method);
        });
        CommandArguments arguments = InterfaceProxy.create(CommandArguments.class,
                Map.of("players", players, "enchantment", enchantment));
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal("enchant");
        new EnchantCommand().configure(builder, "enchant", arguments);
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(builder);
        return dispatcher;
    }

    private static CommandSourceStack console() {
        CommandSender sender = InterfaceProxy.create(CommandSender.class, (_, method, _) -> {
            throw new AssertionError("Empty selections must not query or message the sender: " + method);
        });
        return InterfaceProxy.create(CommandSourceStack.class, Map.of("sender", sender));
    }
}
