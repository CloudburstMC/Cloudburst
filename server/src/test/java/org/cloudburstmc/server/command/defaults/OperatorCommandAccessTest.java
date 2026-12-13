package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.command.ServerCommand;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperatorCommandAccessTest {

    @Test
    void nonOperatorsCannotRunCommandsOrAliasesWithGrantedPermissions() {
        CommandSourceStack visitor = source(false, true);
        CommandSourceStack operator = source(true, true);
        CommandSourceStack restrictedOperator = source(true, false);
        for (ServerCommand command : List.of(new VersionCommand(), new PluginsCommand())) {
            List<String> labels = new ArrayList<>(command.getAliases());
            labels.add(command.getName());
            for (String label : labels) {
                LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(label).requires(command::canUse);
                command.configure(builder, label, InterfaceProxy.create(CommandArguments.class));
                CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
                LiteralCommandNode<CommandSourceStack> node = dispatcher.register(builder);
                assertFalse(node.canUse(visitor), label);
                assertTrue(node.canUse(operator), label);
                assertFalse(node.canUse(restrictedOperator), label);
                assertThrows(CommandSyntaxException.class, () -> dispatcher.execute(label, visitor), label);
            }
        }
    }

    @Test
    void operatorSenderDoesNotAuthorizeNonOperatorInitiator() {
        CommandSourceStack console = source(true, true);
        Player visitor = InterfaceProxy.create(Player.class);
        CommandSourceStack indirect = InterfaceProxy.create(CommandSourceStack.class,
                Map.of("sender", console.sender(), "initiator", visitor));
        assertFalse(new VersionCommand().canUse(indirect));
        assertFalse(new PluginsCommand().canUse(indirect));
    }

    private static CommandSourceStack source(boolean op, boolean permitted) {
        CommandSender sender = InterfaceProxy.create(CommandSender.class,
                Map.of("isOp", op, "hasPermission", permitted));
        return InterfaceProxy.create(CommandSourceStack.class, Map.of("sender", sender));
    }
}
