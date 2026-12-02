package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.CommandUsageException;
import org.cloudburstmc.server.command.network.CommandNetworkData;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.List;
import java.util.Optional;

public class XpCommand extends AdvertisedCommand {
    public XpCommand() {
        super("xp", "commands.xp.description", CommandNetworkData.DEFAULT, "cloudburst.command.xp");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.then(Commands.argument("amount", CommandArgumentTypes.integer(0))
                .executes(this::executeCommand)
                .then(Commands.argument("player", arguments.players())
                        .executes(this::executeCommand)));
        builder.then(Commands.argument("levelAmount", CommandArgumentTypes.postfix("amount", "l"))
                .executes(this::executeCommand)
                .then(Commands.argument("levelPlayer", arguments.players("player"))
                        .executes(this::executeCommand)));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSender sender = sender(context);
        Optional<ExperienceChange> change = readChange(context);
        List<CloudPlayer> players = resolveTargets(context, sender);
        if (change.isEmpty()) {
            return usage();
        }

        new Request(change.orElseThrow(), players).apply(sender);
        return success();
    }

    private static Optional<ExperienceChange> readChange(CommandContext<CommandSourceStack> context) {
        if (hasArgument(context, "amount")) {
            return Optional.of(new ExperienceChange.Points(argumentValue(context, "amount", Integer.class)));
        }
        return ExperienceChange.parseLevels(argumentValue(context, "levelAmount"));
    }

    private static List<CloudPlayer> resolveTargets(CommandContext<CommandSourceStack> context, CommandSender sender)
            throws CommandSyntaxException {
        if (hasArgument(context, "player")) {
            return cloudPlayersArgument(context, "player");
        }
        if (hasArgument(context, "levelPlayer")) {
            return cloudPlayersArgument(context, "levelPlayer");
        }
        if (sender instanceof CloudPlayer player) {
            return List.of(player);
        }
        throw new CommandUsageException();
    }

    private record Request(ExperienceChange change, List<CloudPlayer> players) {
        private Request {
            players = List.copyOf(players);
        }

        private void apply(CommandSender sender) {
            for (CloudPlayer player : this.players) {
                ExperienceChange.Feedback feedback = this.change.apply(new PlayerTarget(player));
                sender.sendMessage(Component.translatable(feedback.key(),
                        Component.text(feedback.amount()), Component.text(player.getName())));
            }
        }
    }

    private record PlayerTarget(CloudPlayer player) implements ExperienceChange.Target {
        @Override
        public int level() {
            return this.player.getExperienceLevel();
        }

        @Override
        public void setLevel(int level) {
            this.player.setExperienceLevel(level);
        }

        @Override
        public void reset() {
            this.player.resetExperience();
        }

        @Override
        public void givePoints(int points) {
            this.player.giveExperiencePoints(points);
        }
    }
}
