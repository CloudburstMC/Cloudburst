package org.cloudburstmc.server.level.provider.leveldb;

import net.daporkchop.ldbjni.LevelDB;
import net.daporkchop.ldbjni.direct.DirectDB;
import net.daporkchop.ldbjni.direct.DirectWriteBatch;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.light.ChunkLight;
import org.cloudburstmc.server.level.light.LightChannel;
import org.cloudburstmc.server.level.provider.leveldb.serializer.ChunkSerializers;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.TestLevels;
import org.iq80.leveldb.Options;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Saves and reads chunks through the chunk serializer, checking that stored light comes back only while the blocks
 * it was lit for are unchanged.
 */
class LevelDBChunkLightTest {

    private static final int CHUNK_VERSION = 42;

    static {
        BlockTestRegistry.ensureInitialized();
    }

    private final Level level = TestLevels.level(0, 32);

    @Test
    void litChunkLightIsReadBackAsStoredLight(@TempDir Path directory) throws IOException {
        try (DirectDB db = open(directory)) {
            LevelChunk chunk = this.finishedChunk();
            chunk.getLight().section(LightChannel.BLOCK, 1).set(LevelChunkSection.blockIndex(4, 3, 5), 15);
            chunk.getLight().section(LightChannel.SKY, 0).fill(15);
            chunk.getLight().markLit();

            this.save(db, chunk);
            LevelChunk read = this.read(db);

            assertEquals(ChunkLight.Status.STORED, read.getLight().getStatus());
            assertEquals(15, read.getBlockLight(4, 19, 5));
            assertEquals(15, read.getSkyLight(9, 2, 9));
        }
    }

    @Test
    void unlitChunkIsReadBackDark(@TempDir Path directory) throws IOException {
        try (DirectDB db = open(directory)) {
            this.save(db, this.finishedChunk());

            assertEquals(ChunkLight.Status.DARK, this.read(db).getLight().getStatus());
        }
    }

    @Test
    void lightSavedAfterItGoesDarkRemovesTheStoredLight(@TempDir Path directory) throws IOException {
        try (DirectDB db = open(directory)) {
            LevelChunk chunk = this.finishedChunk();
            chunk.getLight().markLit();
            this.save(db, chunk);

            LevelChunk stored = this.read(db);
            stored.setBlockState(1, 1, 1, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
            this.save(db, stored);

            assertEquals(ChunkLight.Status.DARK, this.read(db).getLight().getStatus());
        }
    }

    @Test
    void lightIsIgnoredWhenTheStoredBlocksChangedElsewhere(@TempDir Path directory) throws IOException {
        try (DirectDB db = open(directory)) {
            LevelChunk chunk = this.finishedChunk();
            chunk.getLight().markLit();
            this.save(db, chunk);
            byte[] light = db.get(LevelDBKey.LIGHT.getKey(0, 0));
            assertNotNull(light);

            LevelChunk edited = this.finishedChunk();
            edited.setBlockState(2, 2, 2, BlockLayer.PRIMARY, BlockTypes.DIRT.getDefaultState());
            this.save(db, edited);
            db.put(LevelDBKey.LIGHT.getKey(0, 0), light);

            assertEquals(ChunkLight.Status.DARK, this.read(db).getLight().getStatus());
        }
    }

    private LevelChunk finishedChunk() {
        LevelChunk chunk = new LevelChunk(0, 0, this.level, new LevelChunkSection[this.level.getSectionsCount()],
                new int[256], ChunkGenerationStatus.FINISHED, null, List.of());
        chunk.setBlockState(4, 3, 5, BlockLayer.PRIMARY, BlockTypes.STONE.getDefaultState());
        chunk.setBlockState(4, 19, 5, BlockLayer.PRIMARY, BlockTypes.GLOWSTONE.getDefaultState());
        return chunk;
    }

    private void save(DirectDB db, LevelChunk chunk) throws IOException {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            sections[i] = sections[i] == null ? null : sections[i].copy();
        }

        LevelDBChunkSnapshot snapshot = new LevelDBChunkSnapshot(0, 0, this.level.getMinSectionY(), sections,
                chunk.getLight().copyForSave(), ChunkGenerationStatus.FINISHED, List.of(), List.of(), null);
        try (DirectWriteBatch batch = db.createWriteBatch()) {
            ChunkSerializers.serializeChunk(batch, snapshot, CHUNK_VERSION);
            batch.put(LevelDBKey.VERSION.getKey(0, 0), new byte[]{CHUNK_VERSION});
            db.write(batch);
        }
    }

    private LevelChunk read(DirectDB db) {
        LevelChunkBuilder builder = new LevelChunkBuilder(0, 0, this.level);
        builder.setGenerationStatus(ChunkGenerationStatus.FINISHED);
        builder.setStorageVersion(CHUNK_VERSION);
        builder.setHeightMap(new int[256]);
        ChunkSerializers.deserializeChunk(LevelDBStoredChunk.read(db, 0, 0), builder, CHUNK_VERSION);
        return builder.build();
    }

    private static DirectDB open(Path directory) throws IOException {
        return LevelDB.PROVIDER.open(directory.toFile(), new Options().createIfMissing(true));
    }
}
