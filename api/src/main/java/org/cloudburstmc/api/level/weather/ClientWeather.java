package org.cloudburstmc.api.level.weather;

/**
 * Weather shown to clients without changing gameplay weather.
 */
public enum ClientWeather {
    /**
     * Players follow the level. Levels follow gameplay weather.
     */
    INHERIT,
    /**
     * Show no precipitation or thunder.
     */
    CLEAR,
    /**
     * Show precipitation according to the biome, without thunder.
     */
    DOWNFALL,
    /**
     * Show native snowfall in the Overworld. Client biome colors may change.
     */
    SNOW
}
