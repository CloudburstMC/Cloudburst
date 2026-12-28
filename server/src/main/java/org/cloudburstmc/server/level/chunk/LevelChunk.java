package org.cloudburstmc.server.level.chunk;

import com.google.common.base.Preconditions;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.biome.BiomeTypes;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.packet.LevelChunkPacket;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.TickThread;
import org.cloudburstmc.server.level.gameevent.GameEventListenerRegistry;
import org.cloudburstmc.server.level.light.ChunkLight;
import org.cloudburstmc.server.level.light.LightChannel;
import org.cloudburstmc.server.level.light.LightPositions;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudBiomeRegistry;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.scheduler.BlockUpdateScheduler;
import org.cloudburstmc.server.utils.BlockUpdateEntry;

import java.util.*;
import java.util.concurrent.atomic.AtomicIntegerFieldUpdater;
import java.util.concurrent.atomic.AtomicLongFieldUpdater;
import java.util.concurrent.atomic.AtomicReferenceFieldUpdater;
import java.util.function.Consumer;

import static com.google.common.base.Preconditions.checkElementIndex;
import static com.google.common.base.Preconditions.checkNotNull;

/**
 * A chunk column of sections, block entities and entities.
 *
 * <p>Chunks have no locks. While a chunk is generated, the worker task that owns it is the only one touching it.
 * Once it is full, only the tick thread may read or change it, and other threads get an {@link IllegalStateException}.
 */
@Log4j2
public class LevelChunk implements Chunk {

    static final int ARRAY_SIZE = 256;
    private static final SectionBiomes DEFAULT_BIOME = new SectionBiomes(LevelChunkSection.DEFAULT_BIOME_ID);
    private static final SectionBiomes SNOWY_BIOME = new SectionBiomes(CloudBiomeRegistry.get().getRuntimeId(BiomeTypes.ICE_PLAINS));

    private static final int INITIALIZATION_NOT_STARTED = 0;
    private static final int INITIALIZATION_IN_PROGRESS = 1;
    private static final int INITIALIZATION_COMPLETE = 2;

    private static final AtomicLongFieldUpdater<LevelChunk> CONTENT_REVISION_FIELD = AtomicLongFieldUpdater.newUpdater(LevelChunk.class, "contentRevision");
    private static final AtomicLongFieldUpdater<LevelChunk> SAVED_REVISION_FIELD = AtomicLongFieldUpdater.newUpdater(LevelChunk.class, "savedRevision");
    private static final AtomicIntegerFieldUpdater<LevelChunk> INITIALIZED_FIELD = AtomicIntegerFieldUpdater.newUpdater(LevelChunk.class, "initialized");
    private static final AtomicReferenceFieldUpdater<LevelChunk, ChunkGenerationStatus> STATUS_FIELD = AtomicReferenceFieldUpdater.newUpdater(LevelChunk.class, ChunkGenerationStatus.class, "generationStatus");
    private static final AtomicIntegerFieldUpdater<LevelChunk> UNLOADED_FIELD = AtomicIntegerFieldUpdater.newUpdater(LevelChunk.class, "unloaded");

    private final int x;
    private final int z;
    private final Level level;
    private final int minHeight;
    private final int maxHeight;
    private final LevelChunkSection[] sections;
    /**
     * The chunk's light. Light tasks write it off the tick thread while the chunk is full, so reading it is not
     * checked.
     */
    @Getter
    private final ChunkLight light;
    private final int[] heightMap;
    private int @Nullable [] highestBlocks;
    private final Set<CloudPlayer> players = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<CloudEntity> entities = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Int2ObjectMap<BaseBlockEntity> tiles = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<GameEventListenerRegistry> gameEventListeners = new Int2ObjectOpenHashMap<>();

    private List<LevelChunkLoadTask> loadTasks = List.of();

    /**
     * Pending tick entries read from disk, kept until {@link #replayRestoredTicks()} schedules them once the tick
     * container is registered. Each entry's {@code delay} is the number of ticks it had left when the chunk was saved.
     */
    @Setter
    private @Nullable List<BlockUpdateEntry> restoredTicks;

    /**
     * Whether the chunk belongs to the tick thread.
     */
    @Getter
    private boolean full;
    private volatile long contentRevision;
    private volatile long savedRevision;
    private volatile int initialized;
    @Getter
    private volatile ChunkGenerationStatus generationStatus = ChunkGenerationStatus.NEW;
    private volatile int unloaded;

    public LevelChunk(int x, int z, Level level) {
        this.x = x;
        this.z = z;
        this.level = level;
        this.minHeight = level.getMinHeight();
        this.maxHeight = level.getMaxHeight();
        this.sections = new LevelChunkSection[level.getSectionsCount()];
        this.light = new ChunkLight(level.getSectionsCount());
        this.heightMap = new int[ARRAY_SIZE];
        this.initialized = INITIALIZATION_COMPLETE;
    }

    public LevelChunk(int x, int z, Level level, LevelChunkSection[] sections, int[] heightMap, ChunkGenerationStatus generationStatus, @Nullable ChunkLight light, List<LevelChunkLoadTask> loadTasks) {
        this.x = x;
        this.z = z;
        this.level = level;
        this.minHeight = level.getMinHeight();
        this.maxHeight = level.getMaxHeight();
        this.sections = Arrays.copyOf(checkNotNull(sections, "sections"), level.getSectionsCount());
        this.light = light != null && light.sectionCount() == level.getSectionsCount() ? light : new ChunkLight(level.getSectionsCount());
        this.heightMap = Arrays.copyOf(checkNotNull(heightMap, "heightMap"), ARRAY_SIZE);
        this.generationStatus = checkNotNull(generationStatus, "generationStatus");
        this.loadTasks = List.copyOf(checkNotNull(loadTasks, "loadTasks"));
    }

    /**
     * Applies data that could not be restored until the chunk was constructed.
     */
    public void initialize() {
        if (!INITIALIZED_FIELD.compareAndSet(this, INITIALIZATION_NOT_STARTED, INITIALIZATION_IN_PROGRESS)) {
            return;
        }

        List<LevelChunkLoadTask> tasks = this.loadTasks;
        this.loadTasks = List.of();
        for (LevelChunkLoadTask loadTask : tasks) {
            if (loadTask.load(this)) {
                this.markDirty();
            }
        }

        this.createMissingBlockEntities();
        Preconditions.checkState(INITIALIZED_FIELD.compareAndSet(this, INITIALIZATION_IN_PROGRESS, INITIALIZATION_COMPLETE), "chunk initialization is not in progress");
    }

    private void createMissingBlockEntities() {
        CloudBlockEntityRegistry registry = CloudBlockEntityRegistry.get();
        for (int sectionIndex = 0; sectionIndex < this.sections.length; sectionIndex++) {
            LevelChunkSection section = this.sections[sectionIndex];
            if (section == null) {
                continue;
            }

            SectionBlockLayer primary = section.getBlockLayers()[BlockLayerStorage.index(BlockLayer.PRIMARY)];
            if (!primary.maybeHas(state -> registry.forBlock(state.getType()).isPresent())) {
                continue;
            }

            int baseY = this.minHeight + (sectionIndex << 4);
            for (int index = 0; index < LevelChunkSection.SIZE; index++) {
                BlockEntityType<?> type = registry.forBlock(primary.getBlock(index).getType()).orElse(null);
                if (type == null) {
                    continue;
                }

                int x = index >> 8;
                int y = baseY + (index & 15);
                int z = (index >> 4) & 15;
                if (this.getBlockEntity(x, y, z) == null) {
                    Vector3i position = Vector3i.from((this.x << 4) + x, y, (this.z << 4) + z);
                    registry.newEntity(type, this, position);
                    this.markDirty();
                }
            }
        }
    }

    /**
     * Schedules the restored pending ticks, once the chunk's tick container is registered. A second call does
     * nothing.
     */
    public void replayRestoredTicks() {
        this.checkAccess();
        CloudLevel lvl = (CloudLevel) this.level;

        if (this.restoredTicks != null) {
            long gameTime = lvl.getGameTime();
            for (BlockUpdateEntry entry : this.restoredTicks) {
                BlockUpdateScheduler scheduler = entry.type.isLiquid() ? lvl.getLiquidUpdateQueue() : lvl.getBlockUpdateQueue();
                scheduler.add(BlockUpdateEntry.ofWithId(entry.pos, entry.type, gameTime + entry.delay, entry.priority, entry.id));
            }
            this.restoredTicks = null;
        }
    }

    /**
     * Hands the chunk to the tick thread. From now on other threads may no longer touch it.
     */
    public void markFull() {
        TickThread.ensureTickThread("Making a chunk full");
        this.full = true;
    }

    @Override
    public int getX() {
        return this.x;
    }

    @Override
    public int getZ() {
        return this.z;
    }

    @NonNull
    @Override
    public Level getLevel() {
        return this.level;
    }

    @NonNull
    @Override
    public LevelChunkSection getOrCreateSection(int y) {
        this.checkAccess();
        LevelChunkSection section = this.getSection(y);

        if (section == null) {
            section = new LevelChunkSection(CloudBlockRegistry.get());
            this.sections[y] = section;
            this.markDirty();
        }

        return section;
    }

    @Nullable
    @Override
    public LevelChunkSection getSection(int y) {
        checkElementIndex(y, this.sections.length, "section Y");
        return this.sections[y];
    }

    @NonNull
    @Override
    public LevelChunkSection[] getSections() {
        return Arrays.copyOf(this.sections, this.sections.length);
    }

    @NonNull
    @Override
    public BlockState getBlockState(int x, int y, int z, BlockLayer layer) {
        this.checkAccess();
        checkBounds(x, z);
        if (this.isOutsideBuildHeight(y)) {
            return BlockStates.AIR;
        }

        LevelChunkSection section = this.sections[this.sectionIndex(y)];
        return section == null ? BlockStates.AIR : section.getBlockState(x, y & 0xf, z, layer);
    }

    @NonNull
    @Override
    public BlockState setBlockState(int x, int y, int z, BlockLayer layer, BlockState blockState) {
        this.checkAccess();
        checkBounds(x, z);
        if (this.isOutsideBuildHeight(y)) {
            return BlockStates.AIR;
        }

        LevelChunkSection section = this.sections[this.sectionIndex(y)];
        if (section == null) {
            if (blockState == BlockStates.AIR) {
                return BlockStates.AIR;
            }
            section = this.getOrCreateSection(this.sectionIndex(y));
        }

        BlockState previous = section.setBlockState(x, y & 0xf, z, layer, blockState);
        if (previous != blockState) {
            this.light.blockWritten();
            if (layer == BlockLayer.PRIMARY) {
                this.updateHighestBlock(x, y, z, blockState);
            }
        }
        this.markDirty();
        return previous;
    }

    @Override
    public int getHighestBlock(int x, int z) {
        this.checkAccess();
        checkBounds(x, z);
        return this.highestBlocks()[(x << 4) | z];
    }

    /**
     * Returns the y of every column's highest primary-layer block, or -1 for a column without one.
     *
     * @return a copy of the 256 heights, indexed by {@code (x << 4) | z}
     */
    public int[] getHighestBlocks() {
        this.checkAccess();
        return this.highestBlocks().clone();
    }

    /**
     * Returns the column heights, computing them in one pass down the sections on first use. Later primary-layer
     * writes keep them current through {@link #updateHighestBlock}.
     */
    private int[] highestBlocks() {
        int[] highest = this.highestBlocks;
        if (highest != null) {
            return highest;
        }

        highest = new int[256];
        Arrays.fill(highest, -1);
        int unresolved = highest.length;
        int primary = BlockLayerStorage.index(BlockLayer.PRIMARY);
        for (int sectionIdx = this.sections.length - 1; sectionIdx >= 0 && unresolved > 0; sectionIdx--) {
            LevelChunkSection section = this.sections[sectionIdx];
            SectionBlockLayer blocks = section == null ? null : section.getBlockLayers()[primary];
            if (blocks == null || blocks.isEmpty()) {
                continue;
            }

            int baseY = (sectionIdx + (this.minHeight >> 4)) << 4;
            for (int column = 0; column < highest.length; column++) {
                if (highest[column] != -1) {
                    continue;
                }

                for (int y = 15; y >= 0; y--) {
                    if (blocks.getBlock((column << 4) | y) != BlockStates.AIR) {
                        highest[column] = baseY | y;
                        unresolved--;
                        break;
                    }
                }
            }
        }

        this.highestBlocks = highest;
        return highest;
    }

    /**
     * Keeps a computed column height current after a primary-layer write. Placing above the top raises it, and
     * removing the top block scans down for the next one.
     */
    private void updateHighestBlock(int x, int y, int z, BlockState blockState) {
        int[] highest = this.highestBlocks;
        if (highest == null) {
            return;
        }

        int column = (x << 4) | z;
        if (blockState != BlockStates.AIR) {
            if (y > highest[column]) {
                highest[column] = y;
            }
            return;
        }

        if (y != highest[column]) {
            return;
        }

        for (int below = y - 1; below >= this.minHeight; below--) {
            LevelChunkSection section = this.sections[this.sectionIndex(below)];
            if (section == null || section.isEmpty()) {
                below = ((below >> 4) << 4);
                continue;
            }

            if (section.getBlockState(x, below & 0xf, z, BlockLayer.PRIMARY) != BlockStates.AIR) {
                highest[column] = below;
                return;
            }
        }

        highest[column] = -1;
    }

    @Override
    public int @NonNull [] getHeightMap() {
        return this.heightMap.clone();
    }

    @Override
    public int getBiome(int x, int y, int z) {
        this.checkAccess();
        checkBounds(x, z);
        if (this.isOutsideBuildHeight(y)) {
            return LevelChunkSection.DEFAULT_BIOME_ID;
        }

        LevelChunkSection section = this.sections[this.sectionIndex(y)];
        return section == null ? LevelChunkSection.DEFAULT_BIOME_ID : section.getBiome(x, y & 0xf, z);
    }

    @Override
    public void setBiome(int x, int y, int z, int biome) {
        this.checkAccess();
        checkBounds(x, z);
        if (this.isOutsideBuildHeight(y)) {
            return;
        }
        this.getOrCreateSection(this.sectionIndex(y)).setBiome(x, y & 0xf, z, biome);
        this.markDirty();
    }

    @Override
    public void fillColumnBiome(int x, int z, int biomeId) {
        this.checkAccess();
        checkBounds(x, z);
        for (int i = 0; i < this.sections.length; i++) {
            this.getOrCreateSection(i).fillColumnBiome(x, z, biomeId);
        }
        this.markDirty();
    }

    @Override
    public void fillColumnBiomes(int[] biomeIds) {
        this.checkAccess();
        SectionBiomes biomes = SectionBiomes.ofColumns(biomeIds);
        for (int i = 0; i < this.sections.length; i++) {
            this.getOrCreateSection(i).setBiomes(i == 0 ? biomes : biomes.copy());
        }
        this.markDirty();
    }

    @Override
    public void fillBiome(int biomeId) {
        this.checkAccess();
        for (int i = 0; i < this.sections.length; i++) {
            this.getOrCreateSection(i).setBiomes(new SectionBiomes(biomeId));
        }
        this.markDirty();
    }

    @Override
    public int getSkyLight(int x, int y, int z) {
        this.checkAccess();
        checkBounds(x, z);
        if (this.isOutsideBuildHeight(y)) {
            return 0;
        }

        return this.light.section(LightChannel.SKY, this.sectionIndex(y)).get(LevelChunkSection.blockIndex(x, y & 0xf, z));
    }

    @Override
    public int getBlockLight(int x, int y, int z) {
        this.checkAccess();
        checkBounds(x, z);
        if (this.isOutsideBuildHeight(y)) {
            return 0;
        }

        return this.light.section(LightChannel.BLOCK, this.sectionIndex(y)).get(LevelChunkSection.blockIndex(x, y & 0xf, z));
    }

    public void registerEntity(@NonNull CloudEntity entity) {
        this.checkAccess();
        checkNotNull(entity, "entity");
        if (entity instanceof CloudPlayer player) {
            this.players.add(player);
        } else if (this.entities.add(entity) && this.isInitializationComplete()) {
            this.markDirty();
        }
    }

    public void unregisterEntity(CloudEntity entity) {
        this.checkAccess();
        checkNotNull(entity, "entity");
        if (entity instanceof CloudPlayer player) {
            this.players.remove(player);
        } else if (this.entities.remove(entity) && this.isInitializationComplete()) {
            this.markDirty();
        }
    }

    @NonNull
    @Override
    public Set<CloudPlayer> getPlayers() {
        this.checkAccess();
        return Set.copyOf(this.players);
    }

    @NonNull
    @Override
    public Set<CloudEntity> getEntities() {
        this.checkAccess();
        return Set.copyOf(this.entities);
    }

    /**
     * Visits the chunk's non-player entities without copying them. The action must not add entities to or remove
     * them from this chunk.
     */
    public void forEachEntity(Consumer<? super CloudEntity> action) {
        this.checkAccess();
        this.entities.forEach(action);
    }

    @NonNull
    @Override
    public Set<CloudPlayer> getViewers() {
        this.checkAccess();
        return ((CloudLevel) this.level).getChunkPlayers(this.x, this.z);
    }

    public void registerBlockEntity(BlockEntity blockEntity) {
        this.checkAccess();
        checkNotNull(blockEntity, "blockEntity");
        int key = blockKey(blockEntity.getPosition(), this.minHeight);
        if (this.tiles.put(key, (BaseBlockEntity) blockEntity) != blockEntity && this.isInitializationComplete()) {
            this.markDirty();
        }
    }

    public void unregisterBlockEntity(BlockEntity blockEntity) {
        this.checkAccess();
        checkNotNull(blockEntity, "blockEntity");
        int key = blockKey(blockEntity.getPosition(), this.minHeight);
        if (this.tiles.remove(key) == blockEntity && this.isInitializationComplete()) {
            this.markDirty();
        }
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(int x, int y, int z) {
        this.checkAccess();
        checkBounds(x, z);
        return this.tiles.get(blockKey(x, y, z, this.minHeight));
    }

    @NonNull
    @Override
    public Set<BaseBlockEntity> getBlockEntities() {
        this.checkAccess();
        return Set.copyOf(this.tiles.values());
    }

    /**
     * Returns the game event listeners of a section, if the section has any.
     *
     * @param sectionY the section index along the vertical axis
     * @return the listeners, or {@code null} when none are registered
     */
    public @Nullable GameEventListenerRegistry getGameEventListeners(int sectionY) {
        return this.gameEventListeners.get(sectionY);
    }

    /**
     * Returns the game event listeners of a section, creating them when absent. They are dropped again once the
     * last listener is unregistered.
     *
     * @param sectionY the section index along the vertical axis
     */
    public GameEventListenerRegistry getOrCreateGameEventListeners(int sectionY) {
        return this.gameEventListeners.computeIfAbsent(sectionY, y -> new GameEventListenerRegistry(() -> this.gameEventListeners.remove(y)));
    }

    public void advanceGenerationStatus(ChunkGenerationStatus nextStatus) {
        checkNotNull(nextStatus, "nextStatus");
        STATUS_FIELD.accumulateAndGet(this, nextStatus, (current, next) -> {
            Preconditions.checkState(current.compareTo(next) < 0, "invalid generation status transition: %s => %s", current, next);
            return next;
        });
        this.markDirty();
    }

    @Override
    public boolean isGenerated() {
        return this.generationStatus.isAtLeast(ChunkGenerationStatus.GENERATED);
    }

    public boolean isPopulated() {
        return this.generationStatus.isAtLeast(ChunkGenerationStatus.POPULATED);
    }

    public boolean isFinished() {
        return this.generationStatus == ChunkGenerationStatus.FINISHED;
    }

    /**
     * Returns whether the chunk has changed since it was last loaded or saved.
     */
    public boolean isDirty() {
        return this.isGenerated() && this.contentRevision != this.savedRevision;
    }

    public void markDirty() {
        this.markUnsaved();
    }

    /**
     * Records a change to saved state that clients do not see, such as a scheduled tick.
     */
    public void markUnsaved() {
        CONTENT_REVISION_FIELD.incrementAndGet(this);
    }

    /**
     * Captures the content revision represented by a serialized chunk snapshot.
     */
    public long captureSaveRevision() {
        return this.contentRevision;
    }

    /**
     * Acknowledges that a serialized revision was persisted. Changes made after that revision keep the chunk dirty.
     *
     * @param saveRevision the revision captured while serializing
     */
    public void acknowledgeSave(long saveRevision) {
        Preconditions.checkArgument(saveRevision <= this.contentRevision, "saved revision %s is newer than current revision %s", saveRevision, this.contentRevision);
        SAVED_REVISION_FIELD.accumulateAndGet(this, saveRevision, Math::max);
    }

    /**
     * Resets the chunk to a state as if it was never generated.
     */
    public void clear() {
        this.checkAccess();
        Arrays.fill(this.sections, null);
        Arrays.fill(this.heightMap, 0);
        this.highestBlocks = null;
        this.tiles.clear();
        this.entities.clear();
        this.restoredTicks = null;
        this.loadTasks = List.of();
        this.generationStatus = ChunkGenerationStatus.NEW;
        this.markDirty();
    }

    /**
     * Removes the chunk's entities, other than players, and its block entities once it has unloaded. A second call
     * does nothing.
     */
    public void unload() {
        this.checkAccess();
        if (!UNLOADED_FIELD.compareAndSet(this, 0, 1)) {
            return;
        }

        for (CloudEntity entity : this.entities.toArray(CloudEntity[]::new)) {
            if (!(entity instanceof Player)) {
                entity.remove(EntityRemoveCause.UNLOAD);
            }
        }

        for (BaseBlockEntity tile : this.tiles.values().toArray(new BaseBlockEntity[0])) {
            tile.close();
        }

        this.clear();
    }

    /**
     * Encodes the chunk's biomes and section count. Sections are sent when the client requests them.
     */
    public LevelChunkPacket createChunkPacket(boolean snowy) {
        this.checkAccess();
        CloudLevel cloudLevel = (CloudLevel) this.level;
        int sectionCount = cloudLevel.getSectionsCount();

        int highestIdx = sectionCount - 1;
        while (highestIdx >= 0 && (this.sections[highestIdx] == null || this.sections[highestIdx].isEmpty())) {
            highestIdx--;
        }

        ByteBuf buffer = ByteBufAllocator.DEFAULT.ioBuffer();
        try {
            SectionBiomes previous = null;
            for (int i = 0; i < sectionCount; i++) {
                LevelChunkSection section = this.sections[i];
                SectionBiomes biome = snowy ? SNOWY_BIOME : section == null ? DEFAULT_BIOME : section.getBiomes();
                biome.writeToNetwork(buffer, previous);
                previous = biome;
            }
            buffer.writeByte(0); // border blocks (Education Edition only)

            LevelChunkPacket packet = new LevelChunkPacket();
            packet.setChunkX(this.x);
            packet.setChunkZ(this.z);
            packet.setSubChunkLimit(highestIdx + 1);
            packet.setRequestSubChunks(true);
            packet.setDimension(cloudLevel.getDimension());
            packet.setData(buffer.retainedDuplicate());
            return packet;
        } catch (Exception e) {
            log.error("Error whilst encoding chunk", e);
            throw new ChunkException("Unable to create chunk packet", e);
        } finally {
            buffer.release();
        }
    }

    private void checkAccess() {
        if (this.full) {
            TickThread.ensureTickThread("Accessing a loaded chunk");
        }
    }

    private boolean isInitializationComplete() {
        return this.initialized == INITIALIZATION_COMPLETE;
    }

    private boolean isOutsideBuildHeight(int y) {
        return y < this.minHeight || y >= this.maxHeight;
    }

    private int sectionIndex(int y) {
        return (y - this.minHeight) >> 4;
    }

    private static void checkBounds(int x, int z) {
        checkElementIndex(x, 16, "x coordinate");
        checkElementIndex(z, 16, "z coordinate");
    }

    public static int blockKey(Vector3i vector, int minHeight) {
        return blockKey(vector.getX(), vector.getY(), vector.getZ(), minHeight);
    }

    public static int blockKey(int x, int y, int z, int minHeight) {
        return (x & 0xf) | ((z & 0xf) << 4) | (((y - minHeight) & 0x1ff) << 8);
    }

    public static Vector3i fromBlockKey(long chunkKey, int blockKey, int minHeight) {
        int x = (blockKey & 0xf) | (fromKeyX(chunkKey) << 4);
        int z = ((blockKey >>> 4) & 0xf) | (fromKeyZ(chunkKey) << 4);
        int y = ((blockKey >>> 8) & 0x1ff) + minHeight;

        return Vector3i.from(x, y, z);
    }

    public static int blockKeyWithLayer(int x, int y, int z, BlockLayer layer, int minHeight) {
        int encodedLayer = BlockLayerStorage.index(layer);

        return encodedLayer | ((x & 0xf) << 1) | ((z & 0xf) << 5) | (((y - minHeight) & 0x1ff) << 9);
    }

    /**
     * Converts a chunk-local block key to a packed absolute light position.
     * The block-layer bit does not affect the resulting position.
     *
     * @param chunkKey  the packed chunk key from {@link #key(int, int)}
     * @param blockKey  the entry from {@link #blockKeyWithLayer}
     * @param minHeight the level's lowest valid y
     * @return the packed position, see {@link LightPositions#pack}
     */
    public static long lightPosition(long chunkKey, int blockKey, int minHeight) {
        int x = ((blockKey >>> 1) & 0xf) | (fromKeyX(chunkKey) << 4);
        int z = ((blockKey >>> 5) & 0xf) | (fromKeyZ(chunkKey) << 4);
        int y = ((blockKey >>> 9) & 0x1ff) + minHeight;
        return LightPositions.pack(x, y, z);
    }

    public static long key(int x, int z) {
        return (((long) x) << 32) | (z & 0xffffffffL);
    }

    public static int fromKeyX(long key) {
        return (int) (key >> 32);
    }

    public static int fromKeyZ(long key) {
        return (int) key;
    }
}
