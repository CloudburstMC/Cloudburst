package org.cloudburstmc.server.level.light.oracle;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.light.LightChannel;

import java.util.function.LongFunction;

public class OracleChunkLightAccess implements OracleLightAccess {

    private final BlockRegistry registry;
    private final int minHeight;
    private final int maxHeight;
    private final Type type;
    private final LongFunction<Chunk> loadedChunks;
    private final Long2ObjectMap<@Nullable Chunk> chunks = new Long2ObjectOpenHashMap<>();

    public OracleChunkLightAccess(BlockRegistry registry, int minHeight, int maxHeight, Type type, LongFunction<Chunk> loadedChunks) {
        this.registry = registry;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.type = type;
        this.loadedChunks = loadedChunks;
    }

    @Override
    public BlockRegistry registry() {
        return this.registry;
    }

    @Override
    public int minHeight() {
        return this.minHeight;
    }

    @Override
    public int maxHeight() {
        return this.maxHeight;
    }

    @Override
    public @Nullable Sample read(Vector3i position) {
        if (position.getY() < this.minHeight() || position.getY() >= this.maxHeight()) {
            return null;
        }

        Chunk chunk = this.chunk(position);

        if (chunk == null) {
            return null;
        }

        int x = position.getX() & 15;
        int y = position.getY();
        int z = position.getZ() & 15;
        int light = this.type == Type.BLOCK ? chunk.getBlockLight(x, y, z) : chunk.getSkyLight(x, y, z);

        return new Sample(chunk.getBlockState(x, y, z, BlockLayer.PRIMARY), chunk.getBlockState(x, y, z, BlockLayer.SECONDARY), light);
    }

    @Override
    public void write(Vector3i position, int light) {
        if (position.getY() < this.minHeight() || position.getY() >= this.maxHeight()) {
            return;
        }

        Chunk chunk = this.chunk(position);

        if (chunk != null) {
            LightChannel channel = this.type == Type.BLOCK ? LightChannel.BLOCK : LightChannel.SKY;
            int localY = position.getY() - this.minHeight();
            ((LevelChunk) chunk).getLight().section(channel, localY >> 4)
                    .set(LevelChunkSection.blockIndex(position.getX() & 15, localY & 15, position.getZ() & 15), light);
        }
    }

    private @Nullable Chunk chunk(Vector3i position) {
        int x = position.getX() >> 4;
        int z = position.getZ() >> 4;

        long key = LevelChunk.key(x, z);

        Chunk chunk = this.chunks.get(key);

        if (chunk == null && !this.chunks.containsKey(key)) {
            chunk = this.loadedChunks.apply(key);
            this.chunks.put(key, chunk);
        }

        return chunk;
    }
}
