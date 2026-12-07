package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;

/**
 * Handles a queued block event.
 */
@FunctionalInterface
public interface BlockEventHandler {

    /**
     * @param block the block receiving the event
     * @param event the event identifier
     * @param data  the event data
     * @return whether the event was handled
     */
    boolean execute(Block block, int event, int data);
}
