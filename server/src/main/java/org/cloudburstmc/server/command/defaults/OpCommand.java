package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.cloudburstmc.api.command.CommandPermissions;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.player.OfflinePlayer;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.CommandUtils;
import org.cloudburstmc.server.command.network.CommandNetworkData;

public class OpCommand extends AdvertisedCommand {

    public OpCommand() {
        super("op", "commands.op.description", CommandNetworkData.NOT_CHEAT,
                "cloudburst.command.op.give");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.then(Commands.argument("player", CommandArgumentTypes.string())
                .executes(this::executeCommand));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) {
        CommandSender sender = sender(context);
        String name = argumentValue(context, "player");
        OfflinePlayer player = sender.getServer().getOfflinePlayer(name);
        if (!player.isOp()) {
            int configuredLevel = ((CloudServer) sender.getServer()).getConfig().getOpPermissionLevel();
            int level = sender.hasPermission(CommandPermissions.MANAGE_HIGHER_OPERATORS) ? configuredLevel : Math.min(configuredLevel, sender.getOperatorLevel());
            player.setOperatorLevel(level);
        }

        CommandUtils.broadcastCommandMessage(sender, Component.translatable("commands.op.success",
                Component.text(CommandUtils.displayName(player, name))));
        player.getPlayer().ifPresent(onlinePlayer -> onlinePlayer.sendMessage(
                Component.translatable("commands.op.message").color(NamedTextColor.GRAY)));

        return success();
    }
}
