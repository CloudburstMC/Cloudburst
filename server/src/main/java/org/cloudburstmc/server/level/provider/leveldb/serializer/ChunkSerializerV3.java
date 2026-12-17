package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.daporkchop.ldbjni.direct.DirectDB;
import net.daporkchop.ldbjni.direct.DirectWriteBatch;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.server.level.chunk.*;
import org.cloudburstmc.server.level.light.ChunkLight;
import org.cloudburstmc.server.level.light.StoredLight;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBKey;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.zip.CRC32C;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
class ChunkSerializerV3 implements ChunkSerializer {

    static final ChunkSerializer INSTANCE = new ChunkSerializerV3();
    private static final SectionBiomes DEFAULT_BIOME_STORAGE = new SectionBiomes(LevelChunkSection.DEFAULT_BIOME_ID);

    @Override
    public void serialize(DirectWriteBatch db, Chunk chunk) {
        int sectionCount = chunk.getLevel().getSectionsCount();
        int minSectionY = chunk.getLevel().getMinSectionY();

        SectionBiomes previousBiome = null;
        CRC32C blockChecksum = new CRC32C();
        ByteBuf biomeBuffer = ByteBufAllocator.DEFAULT.ioBuffer();
        ByteBuf biomeKeyBuffer = ByteBufAllocator.DEFAULT.ioBuffer();
        ByteBuf subchunkKeyBuffer = ByteBufAllocator.DEFAULT.ioBuffer(10, 10);

        try {
            for (int arrayIndex = 0; arrayIndex < sectionCount; arrayIndex++) {
                LevelChunkSection section = (LevelChunkSection) chunk.getSection(arrayIndex);
                int absoluteSectionY = arrayIndex + minSectionY;

                if (section != null) {
                    ByteBuf buffer = ByteBufAllocator.DEFAULT.ioBuffer();
                    try {
                        section.writeToDisk(buffer);
                        checksum(blockChecksum, absoluteSectionY, buffer);
                        subchunkKeyBuffer.clear();
                        LevelDBKey.SUBCHUNK_PREFIX.writeTo(subchunkKeyBuffer, chunk.getX(), chunk.getZ(), absoluteSectionY);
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
            LevelDBKey.BIOME_STATE.writeTo(biomeKeyBuffer, chunk.getX(), chunk.getZ());
            db.put(biomeKeyBuffer, biomeBuffer);

            writeLight(db, (LevelChunk) chunk, (int) blockChecksum.getValue(), minSectionY);
        } finally {
            biomeBuffer.release();
            biomeKeyBuffer.release();
            subchunkKeyBuffer.release();
        }
    }

    @Override
    public void deserialize(DirectDB db, LevelChunkBuilder chunkBuilder) {
        int chunkX = chunkBuilder.getX();
        int chunkZ = chunkBuilder.getZ();

        byte[] extraData = db.get(LevelDBKey.BLOCK_EXTRA_DATA.getKey(chunkX, chunkZ));
        if (extraData != null) {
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

        ByteBuf subchunkKeyBuf = ByteBufAllocator.DEFAULT.ioBuffer(10, 10);
        try {
            for (int absoluteSectionY = minSectionY; absoluteSectionY <= maxSectionY; absoluteSectionY++) {
                subchunkKeyBuf.clear();
                LevelDBKey.SUBCHUNK_PREFIX.writeTo(subchunkKeyBuf, chunkX, chunkZ, (absoluteSectionY + subChunkKeyOffset) & 0xFF);

                ByteBuf buf = db.getZeroCopy(subchunkKeyBuf);
                if (buf == null) {
                    continue;
                }

                int arrayIndex = absoluteSectionY - minSectionY;

                try {
                    if (!buf.isReadable()) {
                        throw new ChunkException("Empty sub-chunk " + absoluteSectionY);
                    }
                    checksum(blockChecksum, absoluteSectionY, buf);

                    int subChunkVersion = buf.readUnsignedByte();
                    if (subChunkVersion < 8) {
                        chunkBuilder.markDirty();
                    }

                    SectionBlockLayer[] blockStorage = ChunkSectionSerializers.deserialize(buf, chunkBuilder, subChunkVersion);
                    sections[arrayIndex] = new LevelChunkSection(CloudBlockRegistry.get(), blockStorage);
                } finally {
                    buf.release();
                }
            }
        } finally {
            subchunkKeyBuf.release();
        }

        chunkBuilder.setSections(sections);
        readLight(db, chunkBuilder, (int) blockChecksum.getValue(), minSectionY, sectionCount);

        ByteBuf biomeKeyBuf = ByteBufAllocator.DEFAULT.ioBuffer(9, 9);
        try {
            LevelDBKey.BIOME_STATE.writeTo(biomeKeyBuf, chunkX, chunkZ);
            ByteBuf biomeBuf = db.getZeroCopy(biomeKeyBuf);
            int biomeDataOffset = 0;

            if (biomeBuf == null) {
                biomeKeyBuf.clear();
                LevelDBKey.DATA_3D.writeTo(biomeKeyBuf, chunkX, chunkZ);
                biomeBuf = db.getZeroCopy(biomeKeyBuf);
                biomeDataOffset = 512; // skip heightmap
            }

            if (biomeBuf != null) {
                try {
                    biomeBuf.skipBytes(Math.min(biomeDataOffset, biomeBuf.readableBytes()));
                    SectionBiomes previous = null;
                    for (int arrayIndex = 0; arrayIndex < sectionCount; arrayIndex++) {
                        if (!biomeBuf.isReadable()) {
                            break;
                        }
                        SectionBiomes bs = SectionBiomes.readFromDisk(biomeBuf, previous);
                        if (sections[arrayIndex] == null) {
                            sections[arrayIndex] = new LevelChunkSection(
                                    CloudBlockRegistry.get(),
                                    new SectionBlockLayer[]{new SectionBlockLayer(), new SectionBlockLayer()});
                        }
                        sections[arrayIndex].setBiomes(bs);
                        previous = bs;
                    }
                } finally {
                    biomeBuf.release();
                }
            }
        } finally {
            biomeKeyBuf.release();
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
    private static void writeLight(DirectWriteBatch db, LevelChunk chunk, int blockChecksum, int minSectionY) {
        ByteBuf light = StoredLight.write(chunk.getLight(), CloudBlockRegistry.get(), blockChecksum, minSectionY);
        if (light == null) {
            db.delete(LevelDBKey.LIGHT.getKey(chunk.getX(), chunk.getZ()));
            return;
        }

        ByteBuf key = ByteBufAllocator.DEFAULT.ioBuffer(9, 9);
        try {
            LevelDBKey.LIGHT.writeTo(key, chunk.getX(), chunk.getZ());
            db.put(key, light);
        } finally {
            key.release();
            light.release();
        }
    }

    /**
     * Gives the builder the chunk's stored light when it still matches the blocks just read.
     */
    private static void readLight(DirectDB db, LevelChunkBuilder chunkBuilder, int blockChecksum, int minSectionY, int sectionCount) {
        byte[] stored = db.get(LevelDBKey.LIGHT.getKey(chunkBuilder.getX(), chunkBuilder.getZ()));
        if (stored == null) {
            return;
        }

        ChunkLight light = StoredLight.read(Unpooled.wrappedBuffer(stored), CloudBlockRegistry.get(), blockChecksum, minSectionY, sectionCount);
        if (light != null) {
            chunkBuilder.setLight(light);
        }
    }
}
