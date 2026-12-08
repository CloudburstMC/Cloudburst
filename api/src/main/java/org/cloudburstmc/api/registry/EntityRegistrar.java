package org.cloudburstmc.api.registry;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.InteractionEntity;
import org.cloudburstmc.api.entity.InteractionEntityDefinition;

/**
 * Registers entity types during {@link org.cloudburstmc.api.event.server.EntityRegistrationEvent}.
 */
@FunctionalInterface
public interface EntityRegistrar {

    /**
     * Registers an interaction entity type. Create instances through {@link EntityRegistry#create} after registration closes.
     *
     * @param definition the interaction entity definition
     * @return the registered entity type
     * @throws RegistryException     if the identifier is already registered
     * @throws IllegalStateException if called outside the registration event
     */
    EntityType<InteractionEntity> registerInteraction(InteractionEntityDefinition definition);
}
