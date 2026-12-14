package org.cloudburstmc.server.player;

/**
 * Tracks server sleep and the client's wake-up acknowledgement.
 */
public enum SleepPhase {
    AWAKE,
    SLEEPING,
    WAKING
}
