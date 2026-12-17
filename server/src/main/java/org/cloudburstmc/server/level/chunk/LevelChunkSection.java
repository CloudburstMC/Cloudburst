package org.cloudburstmc.server.level.chunk;

import com.google.common.base.Preconditions;
import io.netty.buffer.ByteBuf;
import lombok.Getter;
import lombok.Setter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.level.chunk.ChunkSection;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.Map;
import java.util.function.Predicate;

public class LevelChunkSection implements ChunkSection {

    public static final int DISK_CHUNK_SECTION_VERSION = 8;
    public static final int CHUNK_SECTION_VERSION = 9;
    public static final int SIZE = 4096;
    public static final int DEFAULT_BIOME_ID = 0;

    private final CloudBlockRegistry blockRegistry;
    private final SectionBlockLayer[] storage;

    @Getter
    @Setter
    private SectionBiomes biomes;
    private int tickingBlockCount;

    public LevelChunkSection(CloudBlockRegistry blockRegistry) {
        this(blockRegistry, new SectionBlockLayer[]{new SectionBlockLayer(), new SectionBlockLayer()}, new SectionBiomes(DEFAULT_BIOME_ID));
    }

    public LevelChunkSection(CloudBlockRegistry blockRegistry, SectionBlockLayer[] storage) {
        this(blockRegistry, storage, new SectionBiomes(DEFAULT_BIOME_ID));
    }

    private LevelChunkSection(CloudBlockRegistry blockRegistry, SectionBlockLayer[] storage, SectionBiomes biomes) {
        this.blockRegistry = Preconditions.checkNotNull(blockRegistry, "blockRegistry");
        Preconditions.checkNotNull(storage, "storage");
        Preconditions.checkArgument(storage.length > 1, "Block storage length must be at least 2");
        for (SectionBlockLayer layer : storage) {
            Preconditions.checkNotNull(layer, "storage");
        }

        this.storage = storage;
        this.biomes = biomes;
        recalcTickingBlocks();
    }

    public static int blockIndex(int x, int y, int z) {
        return (x << 8) | (z << 4) | y;
    }

    public static void checkBounds(int x, int y, int z) {
        Preconditions.checkArgument(x >= 0 && x < 16, "x (%s) is not between 0 and 15", x);
        Preconditions.checkArgument(y >= 0 && y < 16, "y (%s) is not between 0 and 15", y);
        Preconditions.checkArgument(z >= 0 && z < 16, "z (%s) is not between 0 and 15", z);
    }

    private static void checkXZ(int x, int z) {
        Preconditions.checkArgument(x >= 0 && x < 16, "x (%s) is not between 0 and 15", x);
        Preconditions.checkArgument(z >= 0 && z < 16, "z (%s) is not between 0 and 15", z);
    }

    public BlockState getBlockState(int x, int y, int z, BlockLayer layer) {
        checkBounds(x, y, z);
        return this.storage[BlockLayerStorage.index(layer)].getBlock(blockIndex(x, y, z));
    }

    public BlockState setBlockState(int x, int y, int z, BlockLayer layer, BlockState blockState) {
        checkBounds(x, y, z);
        int storageIndex = BlockLayerStorage.index(layer);
        int idx = blockIndex(x, y, z);

        BlockState oldState = this.storage[storageIndex].getBlock(idx);
        int tickDelta = 0;
        if (layer == BlockLayer.PRIMARY && oldState.getType() != blockState.getType()) {
            int previous = this.canRandomTick(oldState) ? 1 : 0;
            int next = this.canRandomTick(blockState) ? 1 : 0;
            tickDelta = next - previous;
        }

        this.storage[storageIndex].setBlock(idx, blockState);
        this.tickingBlockCount += tickDelta;
        return oldState;
    }

    /**
     * Returns {@code true} when this section contains at least one block
     * that has the {@code CAN_RANDOM_TICK} component set to {@code true}.
     */
    public boolean isRandomlyTicking() {
        return this.tickingBlockCount > 0;
    }

    /**
     * Returns the current primary state if it can randomly tick, or {@code null} otherwise.
     */
    public @Nullable BlockState getRandomTickingState(int x, int y, int z) {
        BlockState state = this.getBlockState(x, y, z, BlockLayer.PRIMARY);
        return this.canRandomTick(state) ? state : null;
    }

    private boolean canRandomTick(BlockState state) {
        if (state == BlockStates.AIR) {
            return false;
        }

        return this.blockRegistry.isRandomlyTicking(state.getType());
    }

    private void recalcTickingBlocks() {
        this.tickingBlockCount = this.storage[0].count(this::canRandomTick);
    }

    /**
     * Writes this section to the network buffer in sub-chunk request mode. Blocks that show
     * another state to the client are written as that state without changing the section.
     *
     * @param buffer       the buffer to write to
     * @param sectionY     the absolute section Y index
     * @param clientStates the primary states shown to the client, keyed by {@link #blockIndex}
     */
    public void writeToNetwork(ByteBuf buffer, int sectionY, Map<Integer, BlockState> clientStates) {
        int layerCount = effectiveLayerCount();
        buffer.writeByte(CHUNK_SECTION_VERSION);
        buffer.writeByte(layerCount);
        buffer.writeByte(sectionY);
        for (int i = 0; i < layerCount; i++) {
            SectionBlockLayer layer = this.storage[i];
            if (i == 0 && !clientStates.isEmpty()) {
                layer = layer.copyShowing(clientStates);
            }
            layer.writeToNetwork(buffer);
        }
    }

    /**
     * Writes this section to a buffer for on-disk serialization.
     * Uses version 8 format without a section Y byte and omits trailing empty layers.
     */
    public void writeToDisk(ByteBuf buffer) {
        int layerCount = effectiveLayerCount();
        buffer.writeByte(DISK_CHUNK_SECTION_VERSION);
        buffer.writeByte(layerCount);
        for (int i = 0; i < layerCount; i++) {
            this.storage[i].writeToStorage(buffer);
        }
    }

    /**
     * Includes the primary layer and any layers through the last nonempty layer.
     */
    private int effectiveLayerCount() {
        int count = this.storage.length;
        while (count > 1 && this.storage[count - 1].isEmpty()) {
            count--;
        }
        return count;
    }

    /**
     * Sets the biome ID for every Y position in a single XZ column within this section.
     */
    public void fillColumnBiome(int x, int z, int biomeId) {
        checkXZ(x, z);
        for (int y = 0; y < 16; y++) {
            this.biomes.setBiome(blockIndex(x, y, z), biomeId);
        }
    }

    /**
     * Returns the biome ID at the given intra-section coordinates.
     */
    public int getBiome(int x, int y, int z) {
        checkBounds(x, y, z);
        return this.biomes.getBiome(blockIndex(x, y, z));
    }

    /**
     * Sets the biome ID at the given intra-section coordinates.
     */
    public void setBiome(int x, int y, int z, int biomeId) {
        checkBounds(x, y, z);
        this.biomes.setBiome(blockIndex(x, y, z), biomeId);
    }

    public SectionBlockLayer[] getBlockLayers() {
        return storage;
    }

    /**
     * Returns {@code true} when all block storage layers are empty.
     */
    public boolean isEmpty() {
        for (SectionBlockLayer blockStorage : this.storage) {
            if (!blockStorage.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns whether a placed block in either layer emits light. See {@link SectionBlockLayer#hasLightEmitters()}.
     */
    public boolean hasLightEmitters() {
        for (SectionBlockLayer blockStorage : this.storage) {
            if (blockStorage.hasLightEmitters()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether a state in either layer's palette matches. See {@link SectionBlockLayer#maybeHas}.
     */
    public boolean maybeHas(Predicate<BlockState> predicate) {
        for (SectionBlockLayer blockStorage : this.storage) {
            if (blockStorage.maybeHas(predicate)) {
                return true;
            }
        }
        return false;
    }

    public LevelChunkSection copy() {
        SectionBlockLayer[] storage = new SectionBlockLayer[this.storage.length];
        for (int i = 0; i < storage.length; i++) {
            storage[i] = this.storage[i].copy();
        }
        return new LevelChunkSection(this.blockRegistry, storage, this.biomes.copy());
    }
}
