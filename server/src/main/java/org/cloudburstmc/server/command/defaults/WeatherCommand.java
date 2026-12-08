package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.event.level.WeatherChangeCause;
import org.cloudburstmc.api.level.weather.Weather;
import org.cloudburstmc.protocol.bedrock.data.command.CommandParamOption;
import org.cloudburstmc.protocol.bedrock.data.command.CommandPermission;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.network.CommandNetworkData;
import org.cloudburstmc.server.command.network.NetworkArgumentType;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class WeatherCommand extends AdvertisedCommand {

    private static final int MIN_DEFAULT_SECONDS = 300;
    private static final int MAX_DEFAULT_SECONDS = 900;
    private static final int TICKS_PER_SECOND = 20;

    private static final CommandNetworkData NETWORK_DATA = new CommandNetworkData(
            Set.of(), CommandPermission.GAME_DIRECTORS,
            Map.of("query", new CommandNetworkData.LiteralParameter("query", "WeatherQuery")),
            true
    );

    public WeatherCommand() {
        super("weather", "commands.weather.description", NETWORK_DATA, "cloudburst.command.weather");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.then(NetworkArgumentType.argument(
                        "type",
                        CommandArgumentTypes.fixedEnumMapped("WeatherType",
                                value -> Weather.valueOf(value.toUpperCase(Locale.ROOT)), "clear", "rain", "thunder"),
                        new NetworkArgumentType.ParameterOptions(Set.of(CommandParamOption.SUPPRESS_ENUM_AUTOCOMPLETION)))
                .executes(this::executeCommand)
                .then(Commands.argument("duration", CommandArgumentTypes.integer(1, 1_000_000))
                        .executes(this::executeCommand)));
        builder.then(Commands.literal("query").executes(context -> this.executeCommand(context, this::query)));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) {
        Weather weather = argumentValue(context, "type", Weather.class);
        CloudLevel level = (CloudLevel) context.getSource().level();
        int seconds = hasArgument(context, "duration")
                ? argumentValue(context, "duration", Integer.class)
                : level.getRandom().nextInt(MIN_DEFAULT_SECONDS, MAX_DEFAULT_SECONDS + 1);

        if (!level.setWeather(weather, seconds * TICKS_PER_SECOND, WeatherChangeCause.COMMAND)) {
            return failure(context, Component.translatable("cloudburst.command.weather.cancelled"));
        }

        return broadcastSuccess(context, Component.translatable("commands.weather." + weatherName(weather)));
    }

    private int query(CommandContext<CommandSourceStack> context) {
        Weather weather = context.getSource().level().getWeather();
        Component state = Component.translatable("commands.weather.query." + weatherName(weather));
        return success(context, Component.translatable("commands.weather.query", state));
    }

    private static String weatherName(Weather weather) {
        return weather.name().toLowerCase(Locale.ROOT);
    }
}
