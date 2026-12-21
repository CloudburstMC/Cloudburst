package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;

import java.util.Objects;

/**
 * Called before direct block destruction.
 * Cancellation prevents destruction, drops and the break effect.
 */
public class BlockDestroyEvent extends CancellableBlockExpEvent {

    private final BlockState newState;
    private BlockState effectBlock;
    private boolean willDrop;
    private boolean playEffect = true;

    /**
     * @param block       the block to destroy
     * @param newState    the replacement primary state
     * @param effectBlock the state used for the break effect
     * @param experience  the experience to drop
     * @param willDrop    whether to drop items and experience
     */
    public BlockDestroyEvent(Block block, BlockState newState, BlockState effectBlock, int experience, boolean willDrop) {
        super(block, experience);
        this.newState = Objects.requireNonNull(newState, "newState");
        this.effectBlock = Objects.requireNonNull(effectBlock, "effectBlock");
        this.willDrop = willDrop;
    }

    /**
     * Returns the replacement primary-layer state.
     */
    public BlockState getNewState() {
        return this.newState;
    }

    /**
     * Returns the block state used for the break effect.
     */
    public BlockState getEffectBlock() {
        return this.effectBlock;
    }

    /**
     * Sets the break effect's block state. Used only when {@link #playEffect()} is true.
     *
     * @param effectBlock the effect state
     */
    public void setEffectBlock(BlockState effectBlock) {
        this.effectBlock = Objects.requireNonNull(effectBlock, "effectBlock");
    }

    /**
     * Returns whether destruction drops items and experience.
     */
    public boolean willDrop() {
        return this.willDrop;
    }

    /**
     * Controls item and experience drops.
     *
     * @param willDrop whether to drop resources
     */
    public void setWillDrop(boolean willDrop) {
        this.willDrop = willDrop;
    }

    /**
     * Returns whether destruction plays its break effect.
     */
    public boolean playEffect() {
        return this.playEffect;
    }

    /**
     * Sets whether to play the break effect.
     *
     * @param playEffect whether to play the effect
     */
    public void setPlayEffect(boolean playEffect) {
        this.playEffect = playEffect;
    }
}
