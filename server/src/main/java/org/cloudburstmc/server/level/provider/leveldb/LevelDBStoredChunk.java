package org.cloudburstmc.server.level.provider.leveldb;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.server.level.provider.LevelProvider;
import org.iq80.leveldb.DB;
import org.iq80.leveldb.DBIterator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Map;

/**
 * The records stored for one chunk, read in a single pass over the keys that start with its coordinates.
 */
public class LevelDBStoredChunk implements LevelProvider.StoredChunk {

    private static final int PREFIX_LENGTH = 8;

    /**
     * Records by their key's tag.
     */
    private final byte[][] records = new byte[256][];

    /**
     * Sub-chunks by their key's Y byte.
     */
    private final byte[][] subChunks = new byte[256][];

    /**
     * The storage version the chunk was saved with.
     */
    @Getter
    private int version;

    /**
     * Reads every record of a chunk from one consistent view of the database.
     *
     * @return the records, or null when no chunk is stored there
     */
    public static @Nullable LevelDBStoredChunk read(DB db, int chunkX, int chunkZ) {
        byte[] prefix = Arrays.copyOf(LevelDBKey.VERSION.getKey(chunkX, chunkZ), PREFIX_LENGTH);
        LevelDBStoredChunk stored = new LevelDBStoredChunk();
        try (DBIterator iterator = db.iterator()) {
            for (iterator.seek(prefix); iterator.hasNext(); ) {
                Map.Entry<byte[], byte[]> entry = iterator.next();
                byte[] key = entry.getKey();
                if (key.length < PREFIX_LENGTH || !Arrays.equals(key, 0, PREFIX_LENGTH, prefix, 0, PREFIX_LENGTH)) {
                    break;
                }

                if (key.length == PREFIX_LENGTH + 1) {
                    stored.records[key[PREFIX_LENGTH] & 0xFF] = entry.getValue();
                } else if (key.length == PREFIX_LENGTH + 2 && key[PREFIX_LENGTH] == LevelDBKey.SUBCHUNK_PREFIX.getTag()) {
                    stored.subChunks[key[PREFIX_LENGTH + 1] & 0xFF] = entry.getValue();
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to read chunk " + chunkX + "," + chunkZ, exception);
        }

        byte[] version = stored.get(LevelDBKey.VERSION);
        if (version == null || version.length != 1) {
            version = stored.get(LevelDBKey.VERSION_OLD);
        }

        if (version == null || version.length != 1) {
            return null;
        }

        stored.version = version[0] & 0xFF;
        return stored;
    }

    /**
     * Returns the chunk's record of one kind, or null when it has none.
     */
    public byte @Nullable [] get(LevelDBKey key) {
        return this.records[key.getTag() & 0xFF];
    }

    /**
     * Returns the sub-chunk stored under a key's Y byte, or null when there is none.
     */
    public byte @Nullable [] getSubChunk(int keyY) {
        return this.subChunks[keyY & 0xFF];
    }
}
