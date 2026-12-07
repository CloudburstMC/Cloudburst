package org.cloudburstmc.api.event.server;

import org.cloudburstmc.api.registry.ResourcePackRegistrar;

/**
 * Opens resource pack registration, before {@link BlockRegistrationEvent}. The registrar rejects calls once
 * the event returns.
 */
public class ResourcePackRegistrationEvent extends RegistrationEvent<ResourcePackRegistrar> {

    public ResourcePackRegistrationEvent(ResourcePackRegistrar registrar) {
        super(registrar);
    }
}
