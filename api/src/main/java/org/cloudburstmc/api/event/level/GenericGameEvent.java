package org.cloudburstmc.api.event.level;

import com.google.common.base.Preconditions;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEvent;

/**
 * Called when a game event happens in a level, before any listener such as a sculk sensor hears
 * it. Cancelling it keeps every listener from hearing it.
 */
public class GenericGameEvent extends CancellableLevelEvent {

    private final GameEvent event;
    private final Location location;
    private final @Nullable Entity entity;
    private int radius;

    public GenericGameEvent(GameEvent event, Location location, @Nullable Entity entity, int radius) {
        super(location.getLevel());
        this.event = event;
        this.location = location;
        this.entity = entity;
        this.radius = radius;
    }

    /**
     * Gets the game event.
     *
     * @return the game event
     */
    public GameEvent getEvent() {
        return this.event;
    }

    /**
     * Gets the block where the game event happened.
     *
     * @return the location of the block
     */
    public Location getLocation() {
        return this.location;
    }

    /**
     * Gets the entity that caused the game event.
     *
     * @return the entity, or {@code null} when there is none
     */
    public @Nullable Entity getEntity() {
        return this.entity;
    }

    /**
     * Gets the range in blocks within which listeners hear the game event.
     *
     * @return the radius
     */
    public int getRadius() {
        return this.radius;
    }

    /**
     * Changes the range in blocks within which listeners hear the game event.
     *
     * @param radius the new radius, at least 0
     */
    public void setRadius(int radius) {
        Preconditions.checkArgument(radius >= 0, "Radius must be >= 0");
        this.radius = radius;
    }
}
