package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Location;

import static java.util.Objects.requireNonNull;

/**
 * Fired when an entity in a portal is about to use it. Cancelling keeps the entity where it is.
 */
public class EntityPortalRequestEvent extends CancellableEntityEvent {

    private final Location location;
    private final PortalType portalType;

    public EntityPortalRequestEvent(Entity entity, Location location, PortalType portalType) {
        this.entity = requireNonNull(entity, "entity");
        this.location = requireNonNull(location, "location");
        this.portalType = requireNonNull(portalType, "portalType");
    }

    /**
     * Returns where the entity touched the portal.
     */
    public Location getLocation() {
        return this.location;
    }

    public PortalType getPortalType() {
        return this.portalType;
    }
}
