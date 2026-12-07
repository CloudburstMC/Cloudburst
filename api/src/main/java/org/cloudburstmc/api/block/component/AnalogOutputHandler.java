package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.util.Direction;

/**
 * Reads the analog output that a comparator measures from a block.
 */
@FunctionalInterface
public interface AnalogOutputHandler {

    /**
     * @param block     the measured block
     * @param direction the direction from the measured block toward the comparator
     * @return a signal from {@code 0} to {@code 15}
     */
    int execute(Block block, Direction direction);
}
