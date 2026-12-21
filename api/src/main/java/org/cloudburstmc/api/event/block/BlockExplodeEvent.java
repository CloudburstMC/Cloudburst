package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.level.ExplosionBlockInteraction;

import java.util.List;
import java.util.Objects;

/**
 * Called before a block explosion destroys blocks or starts fires.
 * Cancellation prevents block destruction and fire. Entity damage is unaffected.
 */
public class BlockExplodeEvent extends CancellableBlockEvent {

    private final Block explodedBlockState;
    private final List<Block> blocks;
    private final ExplosionBlockInteraction result;
    private float yield;

    /**
     * @param block              the current block at the explosion center
     * @param explodedBlockState the captured source block before it exploded
     * @param blocks             the mutable list of affected blocks
     * @param yield              the fraction of explosion loot that survives
     * @param result             how the explosion interacts with blocks
     */
    public BlockExplodeEvent(Block block, Block explodedBlockState, List<Block> blocks, float yield, ExplosionBlockInteraction result) {
        super(Objects.requireNonNull(block, "block"));
        this.explodedBlockState = Objects.requireNonNull(explodedBlockState, "explodedBlockState");
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.result = Objects.requireNonNull(result, "result");
        this.yield = yield;
    }

    /**
     * Returns the source block captured before the explosion.
     */
    public Block getExplodedBlockState() {
        return this.explodedBlockState;
    }

    /**
     * Returns the mutable list of affected blocks. Changes to this list control which blocks are
     * destroyed or ignited.
     */
    public List<Block> blockList() {
        return this.blocks;
    }

    /**
     * Returns the fraction of explosion loot that survives.
     */
    public float getYield() {
        return this.yield;
    }

    /**
     * Sets the fraction of explosion loot that survives.
     *
     * @param yield the loot survival fraction
     */
    public void setYield(float yield) {
        this.yield = yield;
    }

    /**
     * Returns the explosion's block interaction.
     */
    public ExplosionBlockInteraction getExplosionResult() {
        return this.result;
    }
}
