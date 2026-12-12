package org.cloudburstmc.api.registry;

import org.cloudburstmc.api.level.chunk.ChunkGeneratorFactory;
import org.cloudburstmc.api.util.Identifier;

/**
 * Registers plugin generators during {@link org.cloudburstmc.api.event.server.ChunkGeneratorRegistrationEvent}.
 */
public interface ChunkGeneratorRegistrar {

    /**
     * Registers a generator under a stable ID used by level configuration and storage.
     *
     * @param id           the generator ID
     * @param settingsType the public, immutable type that defines the saved JSON fields
     * @param factory      the factory called when a level uses this generator
     * @param <T>          the settings type
     * @throws IllegalArgumentException if the ID is already registered
     * @throws IllegalStateException    if called outside the registration event
     */
    <T> void register(Identifier id, Class<T> settingsType, ChunkGeneratorFactory<T> factory);
}
