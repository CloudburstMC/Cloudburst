package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.util.collection.IntObjectHashMap;
import io.netty.util.collection.IntObjectMap;
import net.daporkchop.ldbjni.direct.DirectWriteBatch;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBChunkSnapshot;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;

/**
 * Picks the chunk serializer for a chunk storage version.
 */
public class ChunkSerializers {

    private static final IntObjectMap<ChunkSerializer> SERIALIZERS = new IntObjectHashMap<>();

    static {
        SERIALIZERS.put(3, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(4, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(5, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(6, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(7, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(8, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(9, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(10, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(11, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(12, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(13, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(14, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(15, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(16, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(17, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(18, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(19, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(20, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(21, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(22, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(23, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(24, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(25, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(26, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(27, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(28, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(29, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(30, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(31, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(32, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(33, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(34, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(35, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(36, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(37, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(38, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(39, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(40, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(41, ChunkSerializerV3.INSTANCE);
        SERIALIZERS.put(42, ChunkSerializerV3.INSTANCE);
    }

    /**
     * Adds the snapshot's blocks, biomes and light to the chunk's write batch in the given storage version.
     */
    public static void serializeChunk(DirectWriteBatch db, LevelDBChunkSnapshot snapshot, int version) {
        getChunkSerializer(version).serialize(db, snapshot);
    }

    /**
     * Gives the builder the blocks, biomes and light from records stored in the given storage version.
     *
     * @throws UnsupportedOperationException when the version stores blocks by numeric ID
     */
    public static void deserializeChunk(LevelDBStoredChunk stored, LevelChunkBuilder chunkBuilder, int version) {
        getChunkSerializer(version).deserialize(stored, chunkBuilder);
    }

    private static ChunkSerializer getChunkSerializer(int version) {
        if (version >= 0 && version <= 2) {
            throw new UnsupportedOperationException("Numeric-ID chunk storage requires world migration: version " + version);
        }

        ChunkSerializer chunkSerializer = SERIALIZERS.get(version);
        if (chunkSerializer == null) {
            throw new IllegalArgumentException("Invalid chunk serialize version " + version);
        }

        return chunkSerializer;
    }
}
