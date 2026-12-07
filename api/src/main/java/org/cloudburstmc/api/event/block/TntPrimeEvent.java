package org.cloudburstmc.api.event.block;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;

import java.util.Objects;

/**
 * Fired before a TNT block becomes a primed TNT entity.
 */
public class TntPrimeEvent extends CancellableBlockEvent {

    private final TntPrimeCause cause;
    private final @Nullable Entity primingEntity;
    private final @Nullable Block primingBlock;

    /**
     * Creates a cancellable event for a TNT block about to be primed.
     *
     * @param block         the TNT block
     * @param cause         the trigger
     * @param primingEntity the entity that primed the block, or {@code null}
     * @param primingBlock  the block that primed the block, or {@code null}
     */
    public TntPrimeEvent(Block block, TntPrimeCause cause, @Nullable Entity primingEntity, @Nullable Block primingBlock) {
        super(Objects.requireNonNull(block, "block"));
        this.cause = Objects.requireNonNull(cause, "cause");
        this.primingEntity = primingEntity;
        this.primingBlock = primingBlock;
    }

    /**
     * Gets the trigger that primed the block.
     *
     * @return the cause
     */
    public TntPrimeCause getCause() {
        return this.cause;
    }

    /**
     * Gets the entity that primed the block, such as the player who lit it or the explosion
     * source.
     *
     * @return the priming entity, or {@code null} when there is none
     */
    public @Nullable Entity getPrimingEntity() {
        return this.primingEntity;
    }

    /**
     * Gets the block that primed the block, such as a dispenser.
     *
     * @return the priming block, or {@code null} when there is none
     */
    public @Nullable Block getPrimingBlock() {
        return this.primingBlock;
    }
}
