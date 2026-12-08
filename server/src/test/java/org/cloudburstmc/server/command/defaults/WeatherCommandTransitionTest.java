package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.weather.Weather;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.command.CloudCommandSourceStack;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeatherCommandTransitionTest {

    @Test
    void appliesMappedWeatherAndDuration() throws CommandSyntaxException {
        CloudServer server = HeadlessServer.get();
        CloudLevel level = HeadlessServer.level();
        CommandSourceStack source = new CloudCommandSourceStack(server.getConsoleSender(), null, Location.from(level));
        CommandDispatcher<CommandSourceStack> commands = dispatcher();
        Weather previous = level.getWeather();
        int previousDuration = level.getWeatherDuration();

        try {
            assertEquals(1, commands.execute("weather thunder 3", source));
            assertEquals(Weather.THUNDER, level.getWeather());
            assertEquals(60, level.getWeatherDuration());

            assertEquals(1, commands.execute("weather rain", source));
            assertEquals(Weather.RAIN, level.getWeather());
            int duration = level.getWeatherDuration();
            assertTrue(duration >= 6_000 && duration <= 18_000);
            assertEquals(0, duration % 20);

            assertEquals(1, commands.execute("weather clear 1", source));
            assertEquals(Weather.CLEAR, level.getWeather());
            assertEquals(20, level.getWeatherDuration());
        } finally {
            level.setWeather(previous, Math.max(1, previousDuration));
        }
    }

    @Test
    void queriesWeatherWithoutChangingIt() throws CommandSyntaxException {
        CloudLevel level = HeadlessServer.level();
        List<Component> messages = new ArrayList<>();
        CommandSender sender = InterfaceProxy.create(CommandSender.class, (_, method, arguments) -> {
            if (method.getName().equals("sendMessage") && arguments[0] instanceof Component message) {
                messages.add(message);
            }
            return null;
        });
        CommandSourceStack source = new CloudCommandSourceStack(sender, null, Location.from(level));
        Weather previous = level.getWeather();
        int previousDuration = level.getWeatherDuration();

        try {
            assertTrue(level.setWeather(Weather.RAIN, 60));
            assertEquals(1, dispatcher().execute("weather query", source));
            assertEquals(List.of(Component.translatable("commands.weather.query",
                    Component.translatable("commands.weather.query.rain"))), messages);
            assertEquals(Weather.RAIN, level.getWeather());
            assertEquals(60, level.getWeatherDuration());
        } finally {
            level.setWeather(previous, Math.max(1, previousDuration));
        }
    }

    @Test
    void rejectsUnadvertisedWeather() {
        CommandSourceStack source = InterfaceProxy.create(CommandSourceStack.class);
        CommandDispatcher<CommandSourceStack> commands = dispatcher();
        assertThrows(CommandSyntaxException.class, () -> commands.execute("weather snow", source));
        assertThrows(CommandSyntaxException.class, () -> commands.execute("weather query 10", source));
    }

    private static CommandDispatcher<CommandSourceStack> dispatcher() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("weather");
        new WeatherCommand().configure(root, "weather", InterfaceProxy.create(CommandArguments.class));
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(root);
        return dispatcher;
    }
}
