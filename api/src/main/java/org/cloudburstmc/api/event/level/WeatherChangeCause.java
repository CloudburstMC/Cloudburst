package org.cloudburstmc.api.event.level;

/**
 * What triggered a change to gameplay weather.
 */
public enum WeatherChangeCause {
    NATURAL,
    SLEEP,
    COMMAND,
    PLUGIN
}
