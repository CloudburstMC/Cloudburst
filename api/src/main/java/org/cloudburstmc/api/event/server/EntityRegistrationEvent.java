package org.cloudburstmc.api.event.server;

import org.cloudburstmc.api.registry.EntityRegistrar;

/**
 * Opens entity registration after {@link ResourcePackRegistrationEvent}. Use {@link #getRegistrar()} during this event.
 */
public class EntityRegistrationEvent extends RegistrationEvent<EntityRegistrar> {

    public EntityRegistrationEvent(EntityRegistrar registrar) {
        super(registrar);
    }
}
