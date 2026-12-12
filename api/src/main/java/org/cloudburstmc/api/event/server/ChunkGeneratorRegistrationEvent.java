package org.cloudburstmc.api.event.server;

import org.cloudburstmc.api.registry.ChunkGeneratorRegistrar;

/**
 * Opens chunk generator registration before levels load.
 */
public class ChunkGeneratorRegistrationEvent extends RegistrationEvent<ChunkGeneratorRegistrar> {

    /**
     * @param registrar the registrar for this phase
     */
    public ChunkGeneratorRegistrationEvent(ChunkGeneratorRegistrar registrar) {
        super(registrar);
    }
}
