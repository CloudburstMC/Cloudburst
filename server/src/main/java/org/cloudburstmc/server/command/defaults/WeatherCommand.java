package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.CommandUtils;
import org.cloudburstmc.server.command.network.CommandNetworkData;
import org.cloudburstmc.server.player.CloudPlayer;

public class WeatherCommand extends AdvertisedCommand {

    public WeatherCommand() {
        super("weather", "commands.weather.description", CommandNetworkData.DEFAULT,
                "cloudburst.command.weather");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.then(Commands.argument("type", CommandArgumentTypes.fixedEnumNamed("type", "WeatherType", "clear", "rain", "thunder"))
                .executes(this::executeCommand)
                .then(Commands.argument("duration", CommandArgumentTypes.integer(1, 1_000_000))
                        .executes(this::executeCommand)));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) {
        CommandSender sender = sender(context);
        WeatherMode mode = WeatherMode.parse(argumentValue(context, "type"));
        if (mode == null) {
            return usage();
        }
        Level level = sender instanceof CloudPlayer player ? player.getLevel() : sender.getServer().getDefaultLevel();
        int seconds = hasArgument(context, "duration") ? argumentValue(context, "duration", Integer.class) : 600;
        mode.apply(level, seconds * 20);
        CommandUtils.broadcastCommandMessage(sender, Component.translatable(mode.messageKey));
        return success();
    }

    enum WeatherMode {
        CLEAR(false, false, "commands.weather.clear"),
        RAIN(true, null, "commands.weather.rain"),
        THUNDER(null, true, "commands.weather.thunder");

        private final Boolean rain;
        private final Boolean thunder;
        private final String messageKey;

        WeatherMode(Boolean rain, Boolean thunder, String messageKey) {
            this.rain = rain;
            this.thunder = thunder;
            this.messageKey = messageKey;
        }

        static WeatherMode parse(String value) {
            return switch (value) {
                case "clear" -> CLEAR;
                case "rain" -> RAIN;
                case "thunder" -> THUNDER;
                default -> null;
            };
        }

        void apply(Level level, int ticks) {
            // Rain and thunder change first. The timers are set even when a listener cancels the change.
            if (this.rain != null) {
                level.setRaining(this.rain);
            }
            if (this.thunder != null) {
                level.setThundering(this.thunder);
            }
            level.setRainTime(ticks);
            if (this.thunder != null) {
                level.setThunderTime(ticks);
            }
        }
    }
}
