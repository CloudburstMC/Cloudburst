package org.cloudburstmc.api.registry;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.component.ComponentBuilder;
import org.cloudburstmc.api.util.component.ComponentMap;

/**
 * Looks up entity types and creates instances. Use {@link EntityRegistrar} to register a type.
 */
public interface EntityRegistry extends ComponentRegistry<EntityType<?>>, KeyedRegistry<EntityType<?>> {

    /**
     * Creates an entity without spawning it. Call {@link Entity#spawn()} to add it to the level.
     *
     * @param type     entity type
     * @param location the entity's initial location and rotation
     * @param <T>      the entity's API type
     * @return the unspawned entity
     * @throws RegistryException     if the type is not registered
     * @throws IllegalStateException if entity registration has not closed
     */
    <T extends Entity> T create(EntityType<T> type, Location location) throws RegistryException;

    /**
     * Returns the resolved component map for an entity type.
     *
     * @param type entity type
     * @return resolved component map, or {@code null} when the type is unknown
     */
    @Override
    @Nullable ComponentMap getComponents(EntityType<?> type);

    /**
     * Returns a builder for configuring a registered entity type during initialization.
     *
     * @param type registered entity type
     * @return component builder for the type
     * @throws RegistryException     if the type is unknown
     * @throws IllegalStateException if entity registration has closed
     */
    ComponentBuilder configure(EntityType<?> type) throws RegistryException;

    @Override
    default Identifier getId(EntityType<?> value) {
        return value.getId();
    }
}
