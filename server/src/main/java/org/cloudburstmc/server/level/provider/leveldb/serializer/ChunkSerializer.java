package org.cloudburstmc.server.level.provider.leveldb.serializer;

import net.daporkchop.ldbjni.direct.DirectWriteBatch;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBChunkSnapshot;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;

/**
 * Reads and writes a chunk's blocks, biomes and light in one chunk storage version.
 */
interface ChunkSerializer {

    /**
     * Adds the snapshot's blocks, biomes and light to the chunk's write batch.
     */
    void serialize(DirectWriteBatch db, LevelDBChunkSnapshot snapshot);

    /**
     * Gives the builder the blocks, biomes and light from the chunk's stored records.
     */
    void deserialize(LevelDBStoredChunk stored, LevelChunkBuilder chunkBuilder);
}
