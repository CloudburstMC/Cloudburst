package org.cloudburstmc.server.player.manager;

import it.unimi.dsi.fastutil.longs.*;
import lombok.extern.log4j.Log4j2;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.event.player.PlayerChunkLoadEvent;
import org.cloudburstmc.api.event.player.PlayerChunkUnloadEvent;
import org.cloudburstmc.api.level.weather.ClientWeather;
import org.cloudburstmc.math.GenericMath;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.ChunkRadiusUpdatedPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.NetworkChunkPublisherUpdatePacket;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.TickThread;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.system.LevelChunkSystem;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.ArrayList;
import java.util.function.Consumer;

/**
 * Loads and sends the chunks around one player, nearest first.
 *
 * <p>Each chunk in view moves through three steps. It waits in the load queue, then holds a view ticket while the
 * chunk system makes it full, then waits to be sent. Tickets in flight are capped so a large view does not flood the
 * chunk system, and sends per tick are capped by the level's {@code chunk-sending} settings. A chunk's packet is built
 * on the tick when it is sent, so nothing is held for chunks that leave the view first. The server answers the
 * client's sub-chunk requests for each sent chunk, and the chunk is ready once every section was served.
 *
 * <p>Everything runs on the tick thread.
 */
@Log4j2
public class PlayerChunkLoader {

    /**
     * How many view tickets may wait for their chunk at once, as a multiple of the chunks sent per tick.
     */
    public static final int LOADS_PER_SEND = 4;

    private final CloudPlayer player;
    /**
     * Every chunk within the view radius, whatever step it is at.
     */
    private final LongSet viewChunks = new LongOpenHashSet();
    /**
     * Chunks in view with no ticket yet, farthest first, so the nearest is taken from the end.
     */
    private final LongList loadQueue = new LongArrayList();
    /**
     * The ticket held for each chunk past the load queue, until it leaves the view.
     */
    private final Long2ObjectMap<ViewTicket> tickets = new Long2ObjectOpenHashMap<>();
    /**
     * Full chunks not sent yet.
     */
    private final LongSet sendable = new LongOpenHashSet();
    /**
     * Chunks whose biome shell was sent. The client requests their sections after.
     */
    private final LongSet shellSentChunks = new LongOpenHashSet();
    /**
     * Sections the client still has to be served, per chunk.
     */
    private final Long2IntMap pendingSubChunks = new Long2IntOpenHashMap();
    /**
     * Chunks the client has every section of, which it can walk in and see entities in.
     */
    private final Long2ObjectMap<LevelChunk> readyChunks = new Long2ObjectOpenHashMap<>();
    private final LongComparator nearestFirst = this::compareDistanceToPlayer;
    private final LongComparator farthestFirst = (a, b) -> this.compareDistanceToPlayer(b, a);

    private int loadsInFlight;
    /**
     * Chunks still to send without the per-tick limit since the player arrived somewhere new.
     */
    private int arrivalChunks;
    private volatile int chunkRadius;
    private int requestedChunkRadius;
    private int lastQueuedChunkX = Integer.MIN_VALUE;
    private int lastQueuedChunkZ = Integer.MIN_VALUE;
    private int lastQueuedChunkRadius = Integer.MIN_VALUE;
    /**
     * Changes whenever the view is rebuilt, so a loop that fired events can tell a listener moved the player.
     */
    private long viewRevision;

    public PlayerChunkLoader(CloudPlayer player) {
        this.player = player;
    }

    /**
     * Places tickets for queued chunks and sends full ones, up to this tick's limits.
     */
    public void tick() {
        TickThread.ensureTickThread("Sending chunks");
        int perTick = this.chunksPerTick();
        this.startLoads(perTick);
        this.sendReady(perTick);
        this.startLoads(this.chunksPerTick());

        if (this.loadQueue.isEmpty() && this.loadsInFlight == 0 && this.sendable.isEmpty() && !this.viewChunks.isEmpty()) {
            this.arrivalChunks = 0;
        }
    }

    /**
     * Sends the chunks nearest the player without the per-tick limit until the level's {@code arrival-chunks} have
     * gone out. Call when the player arrives somewhere new: on joining, respawning, a teleport or a change of level.
     * A joining player spawns once these have been sent.
     */
    public void beginArrival() {
        this.arrivalChunks = this.player.getLevel().getConfiguration().getChunkSending().arrivalChunks();
    }

    /**
     * Returns whether chunks around the player's arrival point are still being sent at full speed.
     */
    public boolean isArriving() {
        return this.arrivalChunks > 0;
    }

    /**
     * Records that {@code sectionsServed} sections of a chunk were served to the client. Once all of them were, the
     * chunk is ready and its entities are shown to the player.
     */
    public void recordSubChunkServed(int chunkX, int chunkZ, int sectionsServed) {
        TickThread.ensureTickThread("Recording served sub-chunks");
        long key = LevelChunk.key(chunkX, chunkZ);
        if (!this.pendingSubChunks.containsKey(key)) {
            return;
        }

        int remaining = this.pendingSubChunks.get(key) - sectionsServed;
        if (remaining > 0) {
            this.pendingSubChunks.put(key, remaining);
            return;
        }

        this.pendingSubChunks.remove(key);
        this.markReady(key);
    }

    public void pairReadyEntities() {
        this.visitReadyEntities(this::pairEntity);
    }

    public void unpairReadyEntities() {
        this.visitReadyEntities(this::unpairEntity);
    }

    public void resendReadyEntities() {
        this.visitReadyEntities(this::unpairEntity);
        this.visitReadyEntities(this::pairEntity);
    }

    public void pairReadyEntitiesIn(@Nullable LevelChunk chunk) {
        if (chunk != null && this.readyChunks.get(chunk.getKey()) == chunk) {
            this.visitChunkEntities(chunk, this::pairEntity);
        }
    }

    public void queueNewChunks() {
        this.queueNewChunks(this.player.getPosition());
    }

    public void queueNewChunks(Vector3f pos) {
        this.queueNewChunks(pos.getFloorX() >> 4, pos.getFloorZ() >> 4);
    }

    /**
     * Rebuilds the view around a chunk: queues the chunks that came into the radius, releases those that left it and
     * orders the load queue nearest first again.
     */
    public void queueNewChunks(int chunkX, int chunkZ) {
        TickThread.ensureTickThread("Updating the chunk view");
        int radius = GenericMath.clamp(this.requestedChunkRadius, 8, this.getMaxChunkRadius());
        if (this.chunkRadius != radius) {
            this.chunkRadius = radius;
            ChunkRadiusUpdatedPacket packet = new ChunkRadiusUpdatedPacket();
            packet.setRadius(radius);
            this.player.sendPacket(packet);
        }

        if (chunkX == this.lastQueuedChunkX && chunkZ == this.lastQueuedChunkZ && radius == this.lastQueuedChunkRadius) {
            return;
        }

        this.lastQueuedChunkX = chunkX;
        this.lastQueuedChunkZ = chunkZ;
        this.lastQueuedChunkRadius = radius;
        long revision = ++this.viewRevision;
        int radiusSqr = radius * radius;
        boolean changed = false;

        for (int dx = -radius; dx <= radius; ++dx) {
            for (int dz = -radius; dz <= radius; ++dz) {
                if (dx * dx + dz * dz <= radiusSqr) {
                    long key = LevelChunk.key(chunkX + dx, chunkZ + dz);
                    if (this.viewChunks.add(key)) {
                        this.loadQueue.add(key);
                        changed = true;
                    }
                }
            }
        }

        LongList leaving = new LongArrayList();
        for (long key : this.viewChunks) {
            int dx = LevelChunk.fromKeyX(key) - chunkX;
            int dz = LevelChunk.fromKeyZ(key) - chunkZ;
            if (dx * dx + dz * dz > radiusSqr) {
                leaving.add(key);
            }
        }

        for (long key : leaving) {
            this.viewChunks.remove(key);
            this.removeFromView(key);
            changed = true;
            if (this.viewRevision != revision) {
                return;
            }
        }

        this.loadQueue.removeIf(key -> !this.viewChunks.contains(key));
        this.loadQueue.unstableSort(this.farthestFirst);

        if (changed) {
            NetworkChunkPublisherUpdatePacket publisherPacket = new NetworkChunkPublisherUpdatePacket();
            publisherPacket.setPosition(this.player.getPosition().toInt());
            publisherPacket.setRadius(this.chunkRadius << 4);
            this.player.sendPacket(publisherPacket);
        }

        this.startLoads(this.chunksPerTick());
    }

    /**
     * Returns the radius, in chunks, of the area sent first on arriving in a level: the smallest circle holding the
     * level's {@code arrival-chunks}, within this player's view.
     */
    public int getArrivalRadius(CloudLevel level) {
        int threshold = level.getConfiguration().getChunkSending().arrivalChunks();
        int limit = Math.clamp(this.chunkRadius, 1, LevelChunkSystem.MAX_PRELOAD_RADIUS);
        int radius = 0;
        while (radius < limit && chunksWithin(radius) < threshold) {
            radius++;
        }
        return radius;
    }

    public void setChunkRadius(int chunkRadius) {
        this.requestedChunkRadius = Math.max(8, chunkRadius);
        this.queueNewChunks();
    }

    /**
     * Returns whether the client has every section of the chunk, so the player can move in it.
     */
    public boolean isChunkSent(int x, int z) {
        return this.isChunkSent(LevelChunk.key(x, z));
    }

    public boolean isChunkSent(long key) {
        return this.readyChunks.containsKey(key);
    }

    /**
     * Returns whether the chunk is within the view radius, even if none of it was sent.
     */
    public boolean isChunkInView(int x, int z) {
        return this.isChunkInView(LevelChunk.key(x, z));
    }

    public boolean isChunkInView(long key) {
        return this.viewChunks.contains(key);
    }

    /**
     * Drops a chunk from the view so the next view update loads and sends it again.
     */
    public void resendChunk(int chunkX, int chunkZ) {
        long key = LevelChunk.key(chunkX, chunkZ);
        boolean wasInView = this.viewChunks.remove(key);
        this.invalidateQueuedCenter();
        if (wasInView) {
            this.removeFromView(key);
        }
    }

    /**
     * Returns the chunks the client holds: ready chunks and chunks sent as shells for sub-chunk requests.
     */
    public LongSet getSentChunks() {
        LongSet sent = new LongOpenHashSet(this.readyChunks.keySet());
        sent.addAll(this.shellSentChunks);
        return sent;
    }

    public void prepareRegion(Vector3f pos) {
        this.prepareRegion(pos.getFloorX() >> 4, pos.getFloorZ() >> 4);
    }

    public void prepareRegion(int chunkX, int chunkZ) {
        this.clear();
        this.queueNewChunks(chunkX, chunkZ);
    }

    /**
     * Releases every chunk of the view.
     */
    public void clear() {
        TickThread.ensureTickThread("Clearing the chunk view");
        Long2ObjectMap<ViewTicket> tickets = new Long2ObjectOpenHashMap<>(this.tickets);
        Long2ObjectMap<LevelChunk> ready = new Long2ObjectOpenHashMap<>(this.readyChunks);
        this.tickets.clear();
        this.loadQueue.clear();
        this.viewChunks.clear();
        this.sendable.clear();
        this.shellSentChunks.clear();
        this.pendingSubChunks.clear();
        this.readyChunks.clear();
        this.loadsInFlight = 0;
        this.invalidateQueuedCenter();

        for (Long2ObjectMap.Entry<ViewTicket> entry : tickets.long2ObjectEntrySet()) {
            this.releaseView(entry.getLongKey(), entry.getValue(), ready.get(entry.getLongKey()));
        }
    }

    private int chunksPerTick() {
        return Math.max(this.player.getLevel().getConfiguration().getChunkSending().perTick(), this.arrivalChunks);
    }

    /**
     * Places view tickets for the nearest queued chunks while fewer than the cap are waiting for their chunk.
     */
    private void startLoads(int perTick) {
        int cap = Math.max(1, perTick) * LOADS_PER_SEND;
        while (this.loadsInFlight < cap && !this.loadQueue.isEmpty()) {
            long key = this.loadQueue.removeLong(this.loadQueue.size() - 1);
            if (this.viewChunks.contains(key) && !this.tickets.containsKey(key)) {
                this.placeTicket(key);
            }
        }
    }

    private void placeTicket(long key) {
        CloudLevel level = this.player.getLevel();
        ViewTicket ticket = new ViewTicket(level);
        this.tickets.put(key, ticket);
        this.loadsInFlight++;
        level.addPlayerViewChunkTicket(key, this.player).whenComplete((_, failure) -> this.chunkLoaded(key, ticket, failure));
    }

    private void chunkLoaded(long key, ViewTicket ticket, @Nullable Throwable failure) {
        if (this.tickets.get(key) != ticket || ticket.loaded) {
            return;
        }

        ticket.loaded = true;
        this.loadsInFlight--;
        if (failure != null) {
            log.error("Unable to load chunk {}, {} for {}", LevelChunk.fromKeyX(key), LevelChunk.fromKeyZ(key), this.player.getName(), failure);
            this.viewChunks.remove(key);
            this.removeFromView(key);
            this.invalidateQueuedCenter();
            return;
        }

        this.sendable.add(key);
    }

    /**
     * Sends the nearest full chunks, up to {@code perTick} of them.
     */
    private void sendReady(int perTick) {
        if (this.sendable.isEmpty() || perTick <= 0) {
            return;
        }

        long revision = this.viewRevision;
        long[] keys = this.sendable.toLongArray();
        LongArrays.quickSort(keys, this.nearestFirst);
        boolean snowy = this.player.getEffectiveClientWeather() == ClientWeather.SNOW;

        for (long key : keys) {
            if (perTick <= 0) {
                return;
            }

            ViewTicket ticket = this.tickets.get(key);
            LevelChunk chunk = ticket == null ? null : ticket.level.getLoadedChunk(key);
            if (chunk == null) {
                continue;
            }

            LevelChunkPacket packet = chunk.createChunkPacket(snowy);
            int subChunkLimit = packet.getSubChunkLimit();
            if (!this.player.sendPacket(packet)) {
                if (packet.refCnt() > 0) {
                    packet.release();
                }
                return;
            }

            this.sendable.remove(key);
            this.shellSentChunks.add(key);
            perTick--;
            if (this.arrivalChunks > 0) {
                this.arrivalChunks--;
            }

            if (subChunkLimit <= 0) {
                this.markReady(key);
            } else {
                this.pendingSubChunks.put(key, subChunkLimit);
            }

            if (this.viewRevision != revision) {
                return;
            }
        }
    }

    private void markReady(long key) {
        ViewTicket ticket = this.tickets.get(key);
        LevelChunk chunk = ticket == null ? null : ticket.level.getLoadedChunk(key);
        if (chunk == null) {
            throw new IllegalStateException("Cannot complete a view of an unloaded chunk");
        }

        if (this.readyChunks.putIfAbsent(key, chunk) == null) {
            this.visitChunkEntities(chunk, this::pairEntity);
            if (this.readyChunks.get(key) == chunk) {
                this.player.getServer().getEventManager().fire(new PlayerChunkLoadEvent(chunk, this.player));
            }
        }
    }

    private void removeFromView(long key) {
        this.loadQueue.rem(key);
        this.sendable.remove(key);
        this.shellSentChunks.remove(key);
        this.pendingSubChunks.remove(key);
        ViewTicket ticket = this.tickets.remove(key);
        if (ticket != null && !ticket.loaded) {
            ticket.loaded = true;
            this.loadsInFlight--;
        }
        this.releaseView(key, ticket, this.readyChunks.remove(key));
    }

    private void releaseView(long key, @Nullable ViewTicket ticket, @Nullable LevelChunk readyChunk) {
        try {
            if (readyChunk != null) {
                this.visitChunkEntities(readyChunk, this::unpairEntity);
                this.player.getServer().getEventManager().fire(new PlayerChunkUnloadEvent(readyChunk, this.player));
            }
        } finally {
            if (ticket != null) {
                ticket.level.removePlayerViewChunkTicket(key, this.player);
            }
        }
    }

    private void visitReadyEntities(Consumer<CloudEntity> action) {
        for (LevelChunk chunk : new ArrayList<>(this.readyChunks.values())) {
            this.visitChunkEntities(chunk, action);
        }
    }

    private void visitChunkEntities(LevelChunk chunk, Consumer<CloudEntity> action) {
        chunk.getEntities().forEach(action);
        for (CloudPlayer chunkPlayer : chunk.getPlayers()) {
            if (chunkPlayer != this.player) {
                action.accept(chunkPlayer);
            }
        }
    }

    private void pairEntity(CloudEntity entity) {
        if (entity.isAlive()) {
            entity.spawnTo(this.player);
        }
    }

    private void unpairEntity(CloudEntity entity) {
        entity.despawnFrom(this.player);
    }

    private int getMaxChunkRadius() {
        return Math.max(8, this.player.getServer().getViewDistance());
    }

    private int compareDistanceToPlayer(long a, long b) {
        int centerX = this.player.getPosition().getFloorX() >> 4;
        int centerZ = this.player.getPosition().getFloorZ() >> 4;
        int ax = LevelChunk.fromKeyX(a) - centerX;
        int az = LevelChunk.fromKeyZ(a) - centerZ;
        int bx = LevelChunk.fromKeyX(b) - centerX;
        int bz = LevelChunk.fromKeyZ(b) - centerZ;
        return Integer.compare(ax * ax + az * az, bx * bx + bz * bz);
    }

    private void invalidateQueuedCenter() {
        this.viewRevision++;
        this.lastQueuedChunkX = Integer.MIN_VALUE;
        this.lastQueuedChunkZ = Integer.MIN_VALUE;
        this.lastQueuedChunkRadius = Integer.MIN_VALUE;
    }

    private static int chunksWithin(int radius) {
        int count = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * A view ticket held for one chunk in one level.
     */
    private static class ViewTicket {
        private final CloudLevel level;
        /**
         * Whether the chunk finished loading or the ticket stopped waiting for it.
         */
        private boolean loaded;

        private ViewTicket(CloudLevel level) {
            this.level = level;
        }
    }
}
