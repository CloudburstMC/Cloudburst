package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.level.Location;

import static java.util.Objects.requireNonNull;

/**
 * The accepted destination or cancellation location selected by teleport listeners.
 */
public record TeleportRequestResult(Location destination, boolean cancelled) {

    public TeleportRequestResult {
        requireNonNull(destination, "destination");
    }
}
