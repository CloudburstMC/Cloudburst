package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBKey;
import org.cloudburstmc.server.level.provider.leveldb.LevelDBStoredChunk;

/**
 * Reads the {@code DATA_2D} record, which holds the chunk's heightmap.
 */
public class Data2dSerializer {

    /**
     * The size of the record when it also holds one biome per column, after the heightmap.
     */
    private static final int LEGACY_DATA2D_SIZE = 768;

    /**
     * Gives the builder the chunk's heightmap, and its column biomes when the record still holds them.
     */
    public static void deserialize(LevelDBStoredChunk stored, LevelChunkBuilder builder) {
        byte[] data2d = stored.get(LevelDBKey.DATA_2D);
        int[] heightMap = new int[256];

        if (data2d != null) {
            ByteBuf buffer = Unpooled.wrappedBuffer(data2d);
            try {
                int heightMapCount = Math.min(256, buffer.readableBytes() / 2);
                for (int i = 0; i < heightMapCount; i++) {
                    heightMap[i] = buffer.readUnsignedShortLE();
                }

                // Column biomes are spread over every section, and the chunk is saved again in the current format.
                if (data2d.length >= LEGACY_DATA2D_SIZE) {
                    byte[] biomesRaw = new byte[256];
                    buffer.readerIndex(512);
                    int biomeCount = Math.min(256, buffer.readableBytes());
                    buffer.readBytes(biomesRaw, 0, biomeCount);

                    builder.addLoadTask(chunk -> {
                        int sectionCount = chunk.getLevel().getSectionsCount();
                        for (int i = 0; i < sectionCount; i++) {
                            LevelChunkSection section = (LevelChunkSection) chunk.getSection(i);
                            if (section == null) continue;
                            for (int x = 0; x < 16; x++) {
                                for (int z = 0; z < 16; z++) {
                                    int biomeId = biomesRaw[z * 16 + x] & 0xFF;
                                    section.fillColumnBiome(x, z, biomeId);
                                }
                            }
                        }
                        return true;
                    });
                }
            } finally {
                buffer.release();
            }
        }

        builder.setHeightMap(heightMap);
    }
}
