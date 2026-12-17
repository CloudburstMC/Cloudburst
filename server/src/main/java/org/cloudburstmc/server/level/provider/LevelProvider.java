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
     * Loads a chunk using the supplied builder as its construction context. Chunk workers call this for different
     * chunks at the same time, so it must allow concurrent reads.
     *
     * @param chunkBuilder identifies the chunk and receives its persisted state
     * @return the loaded chunk, or {@code null} when no chunk is stored at those coordinates
     */
    @Nullable
    LevelChunk readChunk(LevelChunkBuilder chunkBuilder);

    /**
     * Reads the complete state of a chunk to save: its blocks, block entities, entities and
     * scheduled ticks. Call it on the server thread between ticks, so every part comes from
     * the same moment and matches the state of the neighboring chunks.
     *
     * @param chunk chunk to capture
     * @return the captured state, or {@code null} when the chunk has nothing to store
     */
    @Nullable
    ChunkSave captureChunk(LevelChunk chunk);

    /**
     * Writes a captured chunk asynchronously. The provider takes ownership of the capture and
     * closes it. Writes of the same chunk must be started in the order they were captured.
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
     * The state of one chunk read for saving, waiting to be written.
     */
    interface ChunkSave extends AutoCloseable {

        /**
         * Releases the captured state without writing it.
         */
        @Override
        void close();
    }
}
