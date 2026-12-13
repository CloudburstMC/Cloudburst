package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.network.ProtocolInfo;

import java.util.List;

public class VersionCommand extends AdvertisedCommand {

    public VersionCommand() {
        super("version", "cloudburst.command.version.description", List.of("ver", "about"),
                "cloudburst.command.version");
    }

    @Override
    protected boolean requiresOperator() {
        return true;
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.executes(this::executeCommand);
        builder.then(Commands.argument("plugin", CommandArgumentTypes.text())
                .executes(this::executeCommand));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) {
        CommandSender sender = sender(context);
        if (!hasArgument(context, "plugin")) {
            sender.sendMessage(Component.translatable("cloudburst.server.info.extended",
                    Component.text(sender.getServer().getName()),
                    Component.text(sender.getServer().getImplementationVersion()),
                    Component.text(sender.getServer().getApiVersion()),
                    Component.text(sender.getServer().getVersion()),
                    Component.text(ProtocolInfo.getDefaultProtocolVersion())));
        } else {
            PluginVersionReport.Request request = new PluginVersionReport.Request(argumentValue(context, "plugin"));
            List<Component> report = request.resolve(sender.getServer().getPluginManager())
                    .map(PluginVersionReport::messages)
                    .orElseGet(() -> List.of(Component.translatable("cloudburst.command.version.noSuchPlugin")));
            report.forEach(sender::sendMessage);
        }

        return success();
    }
}
