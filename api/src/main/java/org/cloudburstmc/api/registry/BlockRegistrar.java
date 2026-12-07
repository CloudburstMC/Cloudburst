package org.cloudburstmc.api.registry;

import org.cloudburstmc.api.block.BlockDefinition;
import org.cloudburstmc.api.block.BlockType;

/**
 * Registers custom blocks during {@link org.cloudburstmc.api.event.server.BlockRegistrationEvent}.
 */
@FunctionalInterface
public interface BlockRegistrar {

    /**
     * Registers a block and, if the definition asks for one, its item.
     *
     * @param definition the block definition
     * @return the registered block type
     * @throws IllegalArgumentException if the definition is invalid
     * @throws RegistryException        if the block or item identifier is already registered
     * @throws IllegalStateException    if called outside the registration event
     */
    BlockType register(BlockDefinition definition);
}
