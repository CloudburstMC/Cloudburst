package org.cloudburstmc.server.command.defaults;

import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WeatherCommandTransitionTest {

    @Test
    void clearingUpdatesBothWeatherStatesBeforeBothTimers() {
        assertEquals(List.of("setRaining:false", "setThundering:false", "setRainTime:12000", "setThunderTime:12000"),
                calls(WeatherCommand.WeatherMode.CLEAR, true));
    }

    @Test
    void rainLeavesThunderStateAndTimerUntouched() {
        assertEquals(List.of("setRaining:true", "setRainTime:12000"), calls(WeatherCommand.WeatherMode.RAIN, true));
    }

    @Test
    void thunderUsesTheLevelTransitionAndSetsBothTimers() {
        assertEquals(List.of("setThundering:true", "setRainTime:12000", "setThunderTime:12000"),
                calls(WeatherCommand.WeatherMode.THUNDER, true));
    }

    @Test
    void cancelledTransitionsStillSetRequestedTimers() {
        for (WeatherCommand.WeatherMode mode : WeatherCommand.WeatherMode.values()) {
            assertEquals(calls(mode, true), calls(mode, false));
        }
    }

    @Test
    void mapsOnlyAdvertisedNames() {
        assertSame(WeatherCommand.WeatherMode.CLEAR, WeatherCommand.WeatherMode.parse("clear"));
        assertSame(WeatherCommand.WeatherMode.RAIN, WeatherCommand.WeatherMode.parse("rain"));
        assertSame(WeatherCommand.WeatherMode.THUNDER, WeatherCommand.WeatherMode.parse("thunder"));
        assertNull(WeatherCommand.WeatherMode.parse("invalid"));
    }

    private static List<String> calls(WeatherCommand.WeatherMode mode, boolean transitionAccepted) {
        List<String> calls = new ArrayList<>();
        Level level = InterfaceProxy.create(Level.class, (proxy, method, arguments) -> {
            calls.add(method.getName() + ":" + arguments[0]);
            return method.getReturnType() == boolean.class ? transitionAccepted : null;
        });
        mode.apply(level, 12000);
        return calls;
    }
}
