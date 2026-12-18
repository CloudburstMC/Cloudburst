package org.cloudburstmc.server.level.provider;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.server.level.CloudLevelData;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;

import java.io.Closeable;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Provides persistent storage for one open level.
 *
 * <p>The provider owns its storage resources until {@link #close()} is called.
 */
public interface LevelProvider extends PlayerDataProvider, Closeable {

    /**
     * Reads everything stored for a chunk without decoding it.
     *
     * @return a future of the stored records, or of {@code null} when no chunk is stored there
     */
    CompletableFuture<@Nullable StoredChunk> readChunk(int chunkX, int chunkZ);

    /**
     * Decodes records from {@link #readChunk} into a chunk. Chunk workers call this for different chunks at the same
     * time.
     *
     * @param stored       the records read for the chunk
     * @param chunkBuilder the chunk the records belong to, which receives its stored state
     */
    LevelChunk decodeChunk(StoredChunk stored, LevelChunkBuilder chunkBuilder);

    /**
     * Copies what a save of the chunk stores: its blocks, light, block entities, entities and scheduled ticks. Call it
     * on the server thread between ticks, so every part comes from the same moment and matches the neighboring
     * chunks.
     *
     * @param chunk chunk to capture
     * @return the captured state, or {@code null} when the chunk has nothing to store
     */
    @Nullable
    ChunkSave captureChunk(LevelChunk chunk);

    /**
     * Encodes a captured chunk on the chunk workers and writes it on the I/O pool. Writes of the same chunk must be
     * started in the order they were captured.
     *
     * @param save captured chunk state
     * @return future completed after the chunk is persisted
     */
    CompletableFuture<Void> writeChunk(ChunkSave save);

    /**
     * Atomically persists converted terrain and entity records without loading entities.
     * The caller retains ownership of the imported chunk and must keep it open until completion.
     *
     * @param imported converted chunk whose destination must not already contain a chunk
     * @return future completed after all chunk records are persisted
     */
    CompletableFuture<Void> saveImportedChunk(ImportedChunk imported);

    /**
     * Finalizes imported records after all terrain has been saved.
     * Await completion before opening the destination level for normal use.
     *
     * @return future completed after entities are stored in their position's chunks
     */
    CompletableFuture<Void> completeImport();

    /**
     * Loads the level's persisted state asynchronously.
     *
     * @param initialData complete baseline for fields absent from storage
     * @return future containing the loaded state, or an empty value when no state is stored
     */
    CompletableFuture<Optional<CloudLevelData>> loadLevelData(CloudLevelData initialData);

    /**
     * Persists the level's current state asynchronously.
     *
     * @param levelData level state to persist
     * @return future completed after the level state is persisted
     */
    CompletableFuture<Void> saveLevelData(CloudLevelData levelData);

    /**
     * The records stored for one chunk, waiting to be decoded.
     */
    interface StoredChunk {
    }

    /**
     * The state of one chunk copied for saving, waiting to be written.
     */
    interface ChunkSave {
    }
}
