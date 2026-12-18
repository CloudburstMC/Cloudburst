package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.daporkchop.ldbjni.direct.DirectWriteBatch;
import org.cloudburstmc.server.level.chunk.*;
import org.cloudburstmc.server.level.light.ChunkLight;
import org.cloudburstmc.server.level.light.StoredLight;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBChunkSnapshot;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBKey;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.zip.CRC32C;

/**
 * Stores each section as its own sub-chunk record, with every section's biomes in one record.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
class ChunkSerializerV3 implements ChunkSerializer {

    static final ChunkSerializer INSTANCE = new ChunkSerializerV3();
    private static final SectionBiomes DEFAULT_BIOME_STORAGE = new SectionBiomes(LevelChunkSection.DEFAULT_BIOME_ID);

    @Override
    public void serialize(DirectWriteBatch db, LevelDBChunkSnapshot snapshot) {
        LevelChunkSection[] sections = snapshot.sections();
        int minSectionY = snapshot.minSectionY();

        SectionBiomes previousBiome = null;
        CRC32C blockChecksum = new CRC32C();
        ByteBuf biomeBuffer = ByteBufAllocator.DEFAULT.ioBuffer();
        ByteBuf biomeKeyBuffer = ByteBufAllocator.DEFAULT.ioBuffer();
        ByteBuf subchunkKeyBuffer = ByteBufAllocator.DEFAULT.ioBuffer(10, 10);

        try {
            for (int arrayIndex = 0; arrayIndex < sections.length; arrayIndex++) {
                LevelChunkSection section = sections[arrayIndex];
                int absoluteSectionY = arrayIndex + minSectionY;

                if (section != null) {
                    ByteBuf buffer = ByteBufAllocator.DEFAULT.ioBuffer();
                    try {
                        section.writeToDisk(buffer);
                        checksum(blockChecksum, absoluteSectionY, buffer);
                        subchunkKeyBuffer.clear();
                        LevelDBKey.SUBCHUNK_PREFIX.writeTo(subchunkKeyBuffer, snapshot.chunkX(), snapshot.chunkZ(),
                                absoluteSectionY);
                        db.put(subchunkKeyBuffer, buffer);
                    } finally {
                        buffer.release();
                    }
                }

                SectionBiomes bs = (section != null) ? section.getBiomes() : DEFAULT_BIOME_STORAGE;
                bs.writeToDisk(biomeBuffer, previousBiome);
                previousBiome = bs;
            }

            biomeKeyBuffer.clear();
            LevelDBKey.BIOME_STATE.writeTo(biomeKeyBuffer, snapshot.chunkX(), snapshot.chunkZ());
            db.put(biomeKeyBuffer, biomeBuffer);

            writeLight(db, snapshot, (int) blockChecksum.getValue());
        } finally {
            biomeBuffer.release();
            biomeKeyBuffer.release();
            subchunkKeyBuffer.release();
        }
    }

    @Override
    public void deserialize(LevelDBStoredChunk stored, LevelChunkBuilder chunkBuilder) {
        int chunkX = chunkBuilder.getX();
        int chunkZ = chunkBuilder.getZ();

        if (stored.get(LevelDBKey.BLOCK_EXTRA_DATA) != null) {
            throw new UnsupportedOperationException("Numeric block extra data is no longer supported in chunk " + chunkX + "," + chunkZ);
        }

        int sectionCount = chunkBuilder.getLevel().getSectionsCount();
        int minSectionY = chunkBuilder.getLevel().getMinSectionY();
        LevelChunkSection[] sections = new LevelChunkSection[sectionCount];

        // Chunk versions 24-26 stored subchunk keys with a +4 Y offset.
        int chunkVersion = chunkBuilder.getStorageVersion();
        int subChunkKeyOffset = (chunkVersion >= 24 && chunkVersion <= 26) ? 4 : 0;

        int maxSectionY = minSectionY + sectionCount - 1;
        CRC32C blockChecksum = new CRC32C();
        for (int absoluteSectionY = minSectionY; absoluteSectionY <= maxSectionY; absoluteSectionY++) {
            byte[] subChunk = stored.getSubChunk(absoluteSectionY + subChunkKeyOffset);
            if (subChunk == null) {
                continue;
            }

            if (subChunk.length == 0) {
                throw new ChunkException("Empty sub-chunk " + absoluteSectionY);
            }

            ByteBuf buf = Unpooled.wrappedBuffer(subChunk);
            checksum(blockChecksum, absoluteSectionY, buf);

            int subChunkVersion = buf.readUnsignedByte();
            if (subChunkVersion < 8) {
                chunkBuilder.markDirty();
            }

            SectionBlockLayer[] blockStorage = ChunkSectionSerializers.deserialize(buf, chunkBuilder, subChunkVersion);
            sections[absoluteSectionY - minSectionY] = new LevelChunkSection(CloudBlockRegistry.get(), blockStorage);
        }

        chunkBuilder.setSections(sections);
        readLight(stored, chunkBuilder, (int) blockChecksum.getValue(), minSectionY, sectionCount);

        byte[] biomes = stored.get(LevelDBKey.BIOME_STATE);
        int biomeDataOffset = 0;
        if (biomes == null) {
            biomes = stored.get(LevelDBKey.DATA_3D);
            biomeDataOffset = 512; // skip heightmap
        }

        if (biomes != null) {
            ByteBuf biomeBuf = Unpooled.wrappedBuffer(biomes);
            biomeBuf.skipBytes(Math.min(biomeDataOffset, biomeBuf.readableBytes()));
            SectionBiomes previous = null;
            for (int arrayIndex = 0; arrayIndex < sectionCount; arrayIndex++) {
                if (!biomeBuf.isReadable()) {
                    break;
                }

                SectionBiomes bs = SectionBiomes.readFromDisk(biomeBuf, previous);
                if (sections[arrayIndex] == null) {
                    sections[arrayIndex] = new LevelChunkSection(CloudBlockRegistry.get(), new SectionBlockLayer[]{new SectionBlockLayer(), new SectionBlockLayer()});
                }

                sections[arrayIndex].setBiomes(bs);
                previous = bs;
            }
        }
    }

    /**
     * Adds a stored sub-chunk to the checksum that stored light is matched against.
     */
    private static void checksum(CRC32C checksum, int sectionY, ByteBuf stored) {
        checksum.update(sectionY);
        checksum.update(stored.nioBuffer(stored.readerIndex(), stored.readableBytes()));
    }

    /**
     * Stores the chunk's light when it can be trusted, and otherwise removes any stored light so it is lit again.
     */
    private static void writeLight(DirectWriteBatch db, LevelDBChunkSnapshot snapshot, int blockChecksum) {
        ChunkLight light = snapshot.light();
        ByteBuf encoded = light == null ? null : StoredLight.write(light, CloudBlockRegistry.get(), blockChecksum, snapshot.minSectionY());
        if (encoded == null) {
            db.delete(LevelDBKey.LIGHT.getKey(snapshot.chunkX(), snapshot.chunkZ()));
            return;
        }

        ByteBuf key = ByteBufAllocator.DEFAULT.ioBuffer(9, 9);
        try {
            LevelDBKey.LIGHT.writeTo(key, snapshot.chunkX(), snapshot.chunkZ());
            db.put(key, encoded);
        } finally {
            key.release();
            encoded.release();
        }
    }

    /**
     * Gives the builder the chunk's stored light when it still matches the blocks just read.
     */
    private static void readLight(LevelDBStoredChunk stored, LevelChunkBuilder chunkBuilder, int blockChecksum, int minSectionY, int sectionCount) {
        byte[] encoded = stored.get(LevelDBKey.LIGHT);
        if (encoded == null) {
            return;
        }

        ChunkLight light = StoredLight.read(Unpooled.wrappedBuffer(encoded), CloudBlockRegistry.get(), blockChecksum, minSectionY, sectionCount);
        if (light != null) {
            chunkBuilder.setLight(light);
        }
    }
}
