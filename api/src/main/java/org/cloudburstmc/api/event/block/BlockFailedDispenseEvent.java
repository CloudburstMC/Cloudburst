package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;

/**
 * Called when a dispenser or dropper is triggered while it holds nothing.
 */
public class BlockFailedDispenseEvent extends BlockEvent {

    private boolean playEffect = true;

    public BlockFailedDispenseEvent(Block block) {
        super(block);
    }

    /**
     * Gets whether the block plays its failure click.
     *
     * @return whether the effect plays
     */
    public boolean shouldPlayEffect() {
        return this.playEffect;
    }

    /**
     * Sets whether the block plays its failure click.
     *
     * @param playEffect whether the effect plays
     */
    public void shouldPlayEffect(boolean playEffect) {
        this.playEffect = playEffect;
    }
}
