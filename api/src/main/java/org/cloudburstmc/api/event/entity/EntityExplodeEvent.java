package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.ExplosionBlockInteraction;
import org.cloudburstmc.api.level.Location;

import java.util.List;
import java.util.Objects;

/**
 * Called before an entity explosion destroys blocks or starts fires.
 * Cancellation prevents block destruction and fire. Entity damage is unaffected.
 */
public class EntityExplodeEvent extends CancellableEntityEvent {

    private final Location location;
    private final List<Block> blocks;
    private final ExplosionBlockInteraction result;
    private float yield;

    /**
     * @param entity   the entity that exploded
     * @param location the explosion center
     * @param blocks   the mutable list of affected blocks
     * @param yield    the fraction of explosion loot that survives
     * @param result   how the explosion interacts with blocks
     */
    public EntityExplodeEvent(Entity entity, Location location, List<Block> blocks, float yield, ExplosionBlockInteraction result) {
        this.entity = Objects.requireNonNull(entity, "entity");
        this.location = Objects.requireNonNull(location, "location");
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.result = Objects.requireNonNull(result, "result");
        this.yield = yield;
    }

    /**
     * Returns the explosion center.
     */
    public Location getLocation() {
        return this.location;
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
