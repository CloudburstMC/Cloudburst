package org.cloudburstmc.api.event.server;

import org.cloudburstmc.api.registry.BlockRegistrar;

/**
 * Opens custom block registration, after {@link ResourcePackRegistrationEvent} and before worlds load. The
 * registrar rejects calls once the event returns.
 */
public class BlockRegistrationEvent extends RegistrationEvent<BlockRegistrar> {

    public BlockRegistrationEvent(BlockRegistrar registrar) {
        super(registrar);
    }
}
