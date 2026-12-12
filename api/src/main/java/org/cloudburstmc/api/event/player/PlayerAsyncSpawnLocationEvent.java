package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.player.PlayerProfile;
import org.cloudburstmc.api.player.PlayerSpawnLocation;

import java.util.Objects;
import java.util.Set;

/**
 * Called asynchronously to select where a connecting player enters the world.
 * Select the location before returning and do not access mutable gameplay state.
 * Use {@link PlayerJoinEvent} to configure the player.
 */
public class PlayerAsyncSpawnLocationEvent extends Event {

    private final PlayerProfile profile;
    private final Set<String> loadedLevelIds;
    private PlayerSpawnLocation spawnLocation;

    /**
     * @param profile        the connecting player's profile
     * @param spawnLocation  the saved player location or the default spawn
     * @param loadedLevelIds the IDs of levels loaded when spawn selection began
     */
    public PlayerAsyncSpawnLocationEvent(PlayerProfile profile, PlayerSpawnLocation spawnLocation, Set<String> loadedLevelIds) {
        super(true);
        this.profile = Objects.requireNonNull(profile, "profile");
        this.loadedLevelIds = Set.copyOf(loadedLevelIds);
        this.spawnLocation = Objects.requireNonNull(spawnLocation, "spawnLocation");
    }

    /**
     * @return the connecting player's profile
     */
    public PlayerProfile getProfile() {
        return this.profile;
    }

    /**
     * @return an immutable snapshot of loaded level IDs
     */
    public Set<String> getLoadedLevelIds() {
        return this.loadedLevelIds;
    }

    /**
     * @return the current selection, initially the saved location or default spawn
     */
    public PlayerSpawnLocation getSpawnLocation() {
        return this.spawnLocation;
    }

    /**
     * @param spawnLocation a location in one of the levels in {@link #getLoadedLevelIds()}
     * @throws IllegalArgumentException if the level ID is not in the snapshot
     */
    public void setSpawnLocation(PlayerSpawnLocation spawnLocation) {
        Objects.requireNonNull(spawnLocation, "spawnLocation");
        if (!this.loadedLevelIds.contains(spawnLocation.levelId())) {
            throw new IllegalArgumentException("Spawn level is not loaded: " + spawnLocation.levelId());
        }
        this.spawnLocation = spawnLocation;
    }
}
