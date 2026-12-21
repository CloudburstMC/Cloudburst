package org.cloudburstmc.api.block.component;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.level.ExplosionSettings;

/**
 * Handles a block hit by an explosion.
 */
@FunctionalInterface
public interface BlockExplosionHandler {

    /**
     * @param block     the affected block
     * @param explosion the explosion settings and sources
     * @return whether to destroy the block. Trigger-only explosions never destroy blocks.
     */
    boolean execute(Block block, ExplosionSettings explosion);
}
