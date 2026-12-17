package org.cloudburstmc.server.level.chunk.system;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.light.LevelLightEngine;

/**
 * The steps a chunk goes through from nothing to being ticked.
 *
 * <p>A step may run once the chunk has reached the step before it and, for steps that reach into neighbors, once
 * every chunk within {@link #getNeighbourRadius()} has reached {@link #neighbourRequirement()}. Steps up to
 * {@link #LIT} run on workers, and {@link #FULL} hands the chunk to the tick thread. A chunk becomes full only when
 * every neighbor is finished, so no worker writes blocks into a full chunk.
 */
@Getter
public enum ChunkStatus {
    NONE(0, 0),
    LOADED(0, 0),
    GENERATED(0, 0),
    POPULATED(1, 1),
    FINISHED(1, 1),
    LIT(LevelLightEngine.LIGHT_RADIUS, 1),
    FULL(0, 0);

    private static final ChunkStatus[] VALUES = values();

    /**
     * How far around the chunk the step reads and writes, which no other step may touch while it runs.
     */
    private final int writeRadius;
    /**
     * How far around the chunk the neighbors must have reached {@link #neighbourRequirement()}.
     */
    private final int neighbourRadius;

    ChunkStatus(int writeRadius, int neighbourRadius) {
        this.writeRadius = writeRadius;
        this.neighbourRadius = neighbourRadius;
    }

    /**
     * Returns the status neighbors need before this step can run, or null when the step only touches its chunk.
     * Populating needs generated neighbors, finishing needs populated ones and lighting needs finished ones.
     */
    public @Nullable ChunkStatus neighbourRequirement() {
        return switch (this) {
            case POPULATED -> GENERATED;
            case FINISHED -> POPULATED;
            case LIT -> FINISHED;
            default -> null;
        };
    }

    /**
     * Returns the status neighbors must be held at while a chunk is wanted at this status. It is the requirement of
     * the highest step at or below this one.
     */
    public @Nullable ChunkStatus heldNeighbourStatus() {
        return switch (this) {
            case POPULATED -> GENERATED;
            case FINISHED -> POPULATED;
            case LIT, FULL -> FINISHED;
            default -> null;
        };
    }

    public ChunkStatus next() {
        return VALUES[Math.min(this.ordinal() + 1, VALUES.length - 1)];
    }

    public ChunkStatus previous() {
        return VALUES[Math.max(this.ordinal() - 1, 0)];
    }

    public boolean isAtLeast(ChunkStatus status) {
        return this.ordinal() >= status.ordinal();
    }

    /**
     * Returns the status a chunk read from storage has reached.
     */
    public static ChunkStatus fromStored(ChunkGenerationStatus status) {
        return switch (status) {
            case NEW -> LOADED;
            case GENERATED -> GENERATED;
            case POPULATED -> POPULATED;
            case FINISHED -> FINISHED;
        };
    }

    public static ChunkStatus byOrdinal(int ordinal) {
        return VALUES[ordinal];
    }

    public static int count() {
        return VALUES.length;
    }
}
