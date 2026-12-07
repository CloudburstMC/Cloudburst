package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.util.Direction;

/**
 * Resolves the redstone signal a block emits toward a receiver.
 */
@FunctionalInterface
public interface RedstoneSignalHandler {

    /**
     * @param block     the signal source
     * @param direction the direction from the receiver toward the source
     * @return signal strength from {@code 0} to {@code 15}
     */
    int execute(Block block, Direction direction);
}
