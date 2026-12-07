package org.cloudburstmc.api.registry;

import java.io.IOException;
import java.io.InputStream;

/**
 * Registers resource packs during {@link org.cloudburstmc.api.event.server.ResourcePackRegistrationEvent}.
 */
@FunctionalInterface
public interface ResourcePackRegistrar {

    /**
     * Registers a ZIP or MCPACK archive with a resource pack manifest at its root.
     * The caller retains ownership of the stream.
     *
     * @param archive the pack archive
     * @throws IOException           if the pack cannot be read or registered
     * @throws IllegalStateException if called outside the registration event
     */
    void register(InputStream archive) throws IOException;
}
