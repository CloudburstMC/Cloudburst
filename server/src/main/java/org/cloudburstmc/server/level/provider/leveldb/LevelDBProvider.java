package org.cloudburstmc.server.level.provider.leveldb;

import com.google.common.base.Preconditions;
import lombok.extern.log4j.Log4j2;
import net.daporkchop.ldbjni.LevelDB;
import net.daporkchop.ldbjni.direct.DirectDB;
import net.daporkchop.ldbjni.direct.DirectWriteBatch;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.level.CloudLevelData;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.provider.ImportedChunk;
import org.cloudburstmc.server.level.provider.LevelProvider;
import org.cloudburstmc.server.level.provider.leveldb.serializer.*;
import org.cloudburstmc.server.level.provider.migration.OfflineLevelDBSnapshot;
import org.iq80.leveldb.CompressionType;
import org.iq80.leveldb.Options;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/**
 * Persists native level metadata, chunks and entity records in LevelDB.
 */
@Log4j2
@ParametersAreNonnullByDefault
public class LevelDBProvider implements LevelProvider {

    private static final int CURRENT_CHUNK_VERSION = 42;
    private static final long CACHE_SIZE = 32L * 1024L * 1024L;
    private static final int MAX_OPEN_FILES = 64;

    /**
     * Maximum number of attempts when a chunk write fails transiently.
     */
    private static final int SAVE_MAX_ATTEMPTS = 5;

    private final Path path;
    private final Executor ioExecutor;
    private final Executor workerExecutor;
    private final DirectDB db;
    private volatile boolean closed;

    /**
     * Opens storage for one level. If both metadata files are absent, writes initial metadata
     * only after confirming that the database contains no records, before opening it for use.
     * Existing metadata is validated separately by {@link #loadLevelData(CloudLevelData)}.
     *
     * @param levelId        the level's folder name
     * @param worldPath      the folder holding every level
     * @param initialData    the metadata written when the level is new
     * @param ioExecutor     reads and writes the database
     * @param workerExecutor encodes chunks for saving
     */
    public LevelDBProvider(String levelId, Path worldPath, CloudLevelData initialData, Executor ioExecutor, Executor workerExecutor) throws IOException {
        this.path = worldPath.resolve(levelId);
        this.ioExecutor = Objects.requireNonNull(ioExecutor, "ioExecutor");
        this.workerExecutor = Objects.requireNonNull(workerExecutor, "workerExecutor");
        Objects.requireNonNull(initialData, "initialData");
        if (Files.notExists(this.path.resolve("level.dat"), LinkOption.NOFOLLOW_LINKS) && Files.notExists(this.path.resolve("level.dat_old"), LinkOption.NOFOLLOW_LINKS)) {
            if (!OfflineLevelDBSnapshot.isDatabaseEmpty(this.path)) {
                throw new IOException("Cannot initialize a populated LevelDB database without level metadata: " + this.path);
            }

            LevelDBDataSerializer.INSTANCE.save(initialData, this.path);
        }

        Path dbPath = this.path.resolve("db");
        Files.createDirectories(dbPath);
        Preconditions.checkArgument(Files.isDirectory(dbPath), "db is not a directory");

        Options options = new Options()
                .createIfMissing(true)
                .compressionType(CompressionType.ZLIB_RAW)
                .blockSize(64 * 1024)
                .cacheSize(CACHE_SIZE)
                .maxOpenFiles(MAX_OPEN_FILES);
        this.db = LevelDB.PROVIDER.open(dbPath.toFile(), options);
    }

    @Override
    public CompletableFuture<@Nullable StoredChunk> readChunk(int chunkX, int chunkZ) {
        checkForClosed();
        return CompletableFuture.supplyAsync(() -> LevelDBStoredChunk.read(this.db, chunkX, chunkZ), this.ioExecutor);
    }

    @Override
    public LevelChunk decodeChunk(StoredChunk stored, LevelChunkBuilder chunkBuilder) {
        LevelDBStoredChunk records = (LevelDBStoredChunk) stored;
        byte[] finalizationState = records.get(LevelDBKey.STATE_FINALIZATION);
        if (finalizationState == null) {
            chunkBuilder.setGenerationStatus(ChunkGenerationStatus.FINISHED);
        } else {
            int stateValue = (finalizationState[0] & 0xFF)
                    | ((finalizationState[1] & 0xFF) << 8)
                    | ((finalizationState[2] & 0xFF) << 16)
                    | ((finalizationState[3] & 0xFF) << 24);
            int statusOrdinal = Math.clamp(stateValue + 1, 0, ChunkGenerationStatus.FINISHED.ordinal());
            chunkBuilder.setGenerationStatus(ChunkGenerationStatus.values()[statusOrdinal]);
        }

        int chunkVersion = records.getVersion();
        if (chunkVersion < 7) {
            chunkBuilder.markDirty();
        }

        chunkBuilder.setStorageVersion(chunkVersion);
        ChunkSerializers.deserializeChunk(records, chunkBuilder, chunkVersion);
        Data2dSerializer.deserialize(records, chunkBuilder);

        BlockEntitySerializer.loadBlockEntities(records, chunkBuilder);
        EntitySerializer.loadEntities(records, chunkBuilder);
        PendingTickSerializer.loadPendingTicks(records, chunkBuilder);

        return chunkBuilder.build();
    }

    @Override
    public @Nullable ChunkSave captureChunk(LevelChunk chunk) {
        checkForClosed();
        if (!chunk.isGenerated()) {
            return null;
        }

        LevelDBChunkSnapshot snapshot = snapshot(chunk, BlockEntitySerializer.captureBlockEntities(chunk), EntitySerializer.captureEntities(chunk), PendingTickSerializer.capturePendingTicks(chunk));
        return new LevelDBChunkSave(chunk, snapshot, chunk.captureSaveRevision());
    }

    @Override
    public CompletableFuture<Void> writeChunk(ChunkSave save) {
        checkForClosed();
        LevelDBChunkSave capture = (LevelDBChunkSave) save;
        LevelChunk chunk = capture.chunk();
        return CompletableFuture.supplyAsync(() -> this.encode(capture.snapshot()), this.workerExecutor)
                .thenAcceptAsync(batch -> this.write(batch, chunk, () -> chunk.acknowledgeSave(capture.saveRevision())), this.ioExecutor);
    }

    @Override
    public CompletableFuture<Void> saveImportedChunk(ImportedChunk imported) {
        checkForClosed();
        LevelChunk chunk = imported.chunk();
        int x = chunk.getX();
        int z = chunk.getZ();
        return CompletableFuture.runAsync(() -> {
            if (this.db.get(LevelDBKey.VERSION.getKey(x, z)) != null || this.db.get(LevelDBKey.VERSION_OLD.getKey(x, z)) != null) {
                throw new CompletionException(new IOException("Import destination already contains chunk " + x + "," + z));
            }

            LevelDBChunkSnapshot snapshot = snapshot(chunk, imported.blockEntities(), imported.entities(), imported.pendingTicks());
            this.write(this.encode(snapshot), chunk, () -> {});
        }, this.ioExecutor);
    }

    /**
     * Copies what a save of the chunk stores, on the thread that owns it.
     */
    private static LevelDBChunkSnapshot snapshot(LevelChunk chunk, List<NbtMap> blockEntities, List<NbtMap> entities, @Nullable NbtMap pendingTicks) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i] != null) {
                sections[i] = sections[i].copy();
            }
        }

        return new LevelDBChunkSnapshot(
                chunk.getX(),
                chunk.getZ(),
                chunk.getLevel().getMinSectionY(),
                sections,
                chunk.getLight().copyForSave(),
                chunk.getGenerationStatus(),
                blockEntities,
                entities,
                pendingTicks
        );
    }

    /**
     * Encodes a chunk snapshot into a write batch.
     */
    private DirectWriteBatch encode(LevelDBChunkSnapshot snapshot) {
        int x = snapshot.chunkX();
        int z = snapshot.chunkZ();
        DirectWriteBatch batch = this.db.createWriteBatch();
        try {
            ChunkSerializers.serializeChunk(batch, snapshot, CURRENT_CHUNK_VERSION);

            batch.put(LevelDBKey.VERSION.getKey(x, z), new byte[]{(byte) CURRENT_CHUNK_VERSION});

            int stateValue = snapshot.generationStatus().ordinal() - 1;
            batch.put(LevelDBKey.STATE_FINALIZATION.getKey(x, z), new byte[]{
                    (byte) stateValue,
                    (byte) (stateValue >>> 8),
                    (byte) (stateValue >>> 16),
                    (byte) (stateValue >>> 24)
            });

            BlockEntitySerializer.saveBlockEntities(batch, x, z, snapshot.blockEntities());
            EntitySerializer.saveEntities(batch, x, z, snapshot.entities());
            PendingTickSerializer.savePendingTicks(batch, x, z, snapshot.pendingTicks());
            return batch;
        } catch (Exception exception) {
            try {
                batch.close();
            } catch (IOException closeFailure) {
                exception.addSuppressed(closeFailure);
            }

            throw asCompletionException("Could not save chunk (" + x + ", " + z + ')', exception);
        }
    }

    /**
     * Wraps a failure for a future, keeping one that is already wrapped.
     */
    private static CompletionException asCompletionException(String message, Exception exception) {
        if (exception instanceof CompletionException completionException) {
            return completionException;
        }

        return new CompletionException(message, exception);
    }

    /**
     * Writes a batch from {@link #encode} and releases it.
     */
    private void write(DirectWriteBatch batch, LevelChunk chunk, Runnable onSuccess) {
        try (batch) {
            writeBatch(batch, "chunk (" + chunk.getX() + ", " + chunk.getZ() + ')', onSuccess);
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to release the write batch of chunk (" + chunk.getX() + ", " + chunk.getZ() + ')', exception);
        }
    }

    /**
     * Writes the batch, trying again after a short wait when a write fails, and runs {@code onSuccess} once it is
     * written.
     *
     * @param operation what is being saved, used in log and exception messages
     */
    private void writeBatch(DirectWriteBatch batch, String operation, Runnable onSuccess) {
        Exception lastFailure = null;
        for (int attempt = 1; attempt <= SAVE_MAX_ATTEMPTS; attempt++) {
            try {
                this.db.write(batch);
            } catch (Exception exception) {
                lastFailure = exception;
                log.warn("Write attempt {}/{} failed for {}: {}", attempt, SAVE_MAX_ATTEMPTS, operation, exception.getMessage());
                if (attempt < SAVE_MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(50L * attempt);
                    } catch (InterruptedException interruptedException) {
                        Thread.currentThread().interrupt();
                        throw new CompletionException("Interrupted while saving " + operation, interruptedException);
                    }
                }
                continue;
            }

            onSuccess.run();
            return;
        }

        throw new CompletionException("Failed to save " + operation + " after " + SAVE_MAX_ATTEMPTS + " attempts", lastFailure);
    }

    @Override
    public CompletableFuture<Void> completeImport() {
        checkForClosed();
        return CompletableFuture.runAsync(() -> {
            try {
                ImportedChunkSerializer.relocateEntities(this.db);
            } catch (IOException failure) {
                throw new CompletionException("Unable to finalize imported entities", failure);
            }
        }, this.ioExecutor);
    }

    @Override
    public CompletableFuture<Optional<CloudLevelData>> loadLevelData(CloudLevelData initialData) {
        checkForClosed();

        return CompletableFuture.supplyAsync(() -> {
            try {
                return LevelDBDataSerializer.INSTANCE.load(initialData, this.path);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, this.ioExecutor);
    }

    @Override
    public CompletableFuture<Void> saveLevelData(CloudLevelData levelData) {
        checkForClosed();
        return CompletableFuture.runAsync(() -> {
            try {
                LevelDBDataSerializer.INSTANCE.save(levelData, path);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, this.ioExecutor);
    }

    @Override
    public void close() throws IOException {
        this.closed = true;
        this.db.close();
    }

    private void checkForClosed() {
        Preconditions.checkState(!closed, "LevelProvider closed");
    }

    private record LevelDBChunkSave(LevelChunk chunk, LevelDBChunkSnapshot snapshot, long saveRevision) implements ChunkSave {
    }
}
