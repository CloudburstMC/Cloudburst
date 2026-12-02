package org.cloudburstmc.api.event.player;

/**
 * How a player asked to start or stop flying.
 */
public enum FlightRequestSource {
    /**
     * The player started or stopped flying through movement input.
     */
    MOVEMENT_INPUT,
    /**
     * The player sent a request to change their abilities.
     */
    ABILITY_REQUEST
}
