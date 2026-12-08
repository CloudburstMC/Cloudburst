package org.cloudburstmc.api.event.level;

import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.weather.Weather;

import java.util.Objects;

/**
 * Fired before gameplay weather changes. Cancelling keeps the current weather.
 * Client weather overrides do not fire this event.
 */
public class WeatherChangeEvent extends CancellableWeatherEvent {

    private final Weather previousWeather;
    private final Weather newWeather;
    private final WeatherChangeCause cause;

    public WeatherChangeEvent(Level level, Weather previousWeather, Weather newWeather, WeatherChangeCause cause) {
        super(level);
        this.previousWeather = Objects.requireNonNull(previousWeather, "previousWeather");
        this.newWeather = Objects.requireNonNull(newWeather, "newWeather");
        this.cause = Objects.requireNonNull(cause, "cause");
    }

    public Weather previousWeather() {
        return this.previousWeather;
    }

    public Weather newWeather() {
        return this.newWeather;
    }

    public WeatherChangeCause cause() {
        return this.cause;
    }
}
