package org.cloudburstmc.server.level.chunk.system;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import lombok.Getter;
import lombok.Setter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.server.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The state of one chunk position in a {@link LevelChunkSystem}.
 *
 * <p>The chunk and its status may be read from any thread. Everything else belongs to the system's lock.
 */
public class ChunkHolder {

    @Getter
    private final int x;
    @Getter
    private final int z;
    @Getter
    private final long key;
    private final int[] requests = new int[ChunkStatus.count()];
    @SuppressWarnings("unchecked")
    private final CompletableFuture<LevelChunk>[] futures = new CompletableFuture[ChunkStatus.count()];
    private final Object2IntOpenHashMap<Ticket> tickets = new Object2IntOpenHashMap<>();

    @Getter
    @Setter
    private volatile @Nullable LevelChunk chunk;
    @Getter
    private volatile ChunkStatus status = ChunkStatus.NONE;
    @Getter
    @Setter
    private ChunkStatus target = ChunkStatus.NONE;
    /**
     * The status this holder requests of its neighbors, or null when it requests nothing of them.
     */
    @Getter
    @Setter
    private @Nullable ChunkStatus heldNeighbours;
    @Getter
    @Setter
    private TaskPriority priority = TaskPriority.LOW;
    @Getter
    @Setter
    private @Nullable AreaTaskQueue.Task task;
    /**
     * Whether a step is running or waiting to run for this chunk.
     */
    @Getter
    @Setter
    private boolean working;
    @Getter
    @Setter
    private boolean unloadQueued;
    @Getter
    private boolean removed;
    @Getter
    private @Nullable Throwable failure;
    /**
     * Whether the chunk is new and goes through generation.
     */
    @Getter
    private boolean newChunk;
    /**
     * Whether the chunk was populated since it loaded and its population event is still to be fired.
     */
    @Getter
    @Setter
    private boolean populationEventPending;

    public ChunkHolder(long key) {
        this.key = key;
        this.x = LevelChunk.fromKeyX(key);
        this.z = LevelChunk.fromKeyZ(key);
    }

    /**
     * Returns the chunk once it has reached {@code status}, or null.
     */
    public @Nullable LevelChunk getChunkAt(ChunkStatus status) {
        return this.status.isAtLeast(status) ? this.chunk : null;
    }

    /**
     * Records the reached status and takes the futures waiting for it or anything below it, which the caller
     * completes once it no longer holds the system's lock.
     */
    public List<CompletableFuture<LevelChunk>> reach(ChunkStatus status) {
        this.status = status;
        List<CompletableFuture<LevelChunk>> reached = new ArrayList<>(0);
        for (int i = 0; i <= status.ordinal(); i++) {
            if (this.futures[i] != null) {
                reached.add(this.futures[i]);
                this.futures[i] = null;
            }
        }
        return reached;
    }

    /**
     * Returns a future completed once the chunk reaches {@code status}.
     */
    public CompletableFuture<LevelChunk> future(ChunkStatus status) {
        if (this.failure != null) {
            return CompletableFuture.failedFuture(this.failure);
        }

        if (this.status.isAtLeast(status)) {
            return CompletableFuture.completedFuture(this.chunk);
        }

        CompletableFuture<LevelChunk> future = this.futures[status.ordinal()];
        if (future == null) {
            future = new CompletableFuture<>();
            this.futures[status.ordinal()] = future;
        }

        return future;
    }

    /**
     * Stops all further work and takes every waiting future, which the caller fails once it no longer holds the
     * system's lock.
     */
    public List<CompletableFuture<LevelChunk>> fail(Throwable failure) {
        this.failure = failure;
        this.working = false;
        List<CompletableFuture<LevelChunk>> failed = new ArrayList<>(0);
        for (int i = 0; i < this.futures.length; i++) {
            if (this.futures[i] != null) {
                failed.add(this.futures[i]);
                this.futures[i] = null;
            }
        }
        return failed;
    }

    public boolean isFailed() {
        return this.failure != null;
    }

    /**
     * Counts one more request for the chunk to reach {@code status}.
     */
    public void addRequest(ChunkStatus status) {
        this.requests[status.ordinal()]++;
    }

    /**
     * Drops one request for {@code status}.
     *
     * @throws IllegalStateException when there is no such request
     */
    public void removeRequest(ChunkStatus status) {
        if (this.requests[status.ordinal()] <= 0) {
            throw new IllegalStateException("No request for " + status + " at chunk " + this.x + ", " + this.z);
        }

        this.requests[status.ordinal()]--;
    }

    /**
     * Returns the highest status anything requests, or {@link ChunkStatus#NONE}.
     */
    public ChunkStatus requestedStatus() {
        for (int i = this.requests.length - 1; i > 0; i--) {
            if (this.requests[i] > 0) {
                return ChunkStatus.byOrdinal(i);
            }
        }
        return ChunkStatus.NONE;
    }

    public void markRemoved() {
        this.removed = true;
    }

    public void markNewChunk() {
        this.newChunk = true;
    }

    /**
     * Adds one count of a ticket.
     */
    public void addTicket(ChunkTicketType type, Object identifier) {
        this.tickets.addTo(new Ticket(type, identifier), 1);
    }

    /**
     * Removes one count of a ticket, returning whether it was held.
     */
    public boolean removeTicket(ChunkTicketType type, Object identifier) {
        Ticket ticket = new Ticket(type, identifier);
        int count = this.tickets.getInt(ticket);
        if (count <= 0) {
            return false;
        }

        if (count == 1) {
            this.tickets.removeInt(ticket);
        } else {
            this.tickets.put(ticket, count - 1);
        }

        return true;
    }

    private record Ticket(ChunkTicketType type, Object identifier) {
    }
}
