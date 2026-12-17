package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.buffer.ByteBuf;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.SectionBlockLayer;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
class ChunkSectionSerializerV8 implements ChunkSectionSerializer {

    static final ChunkSectionSerializer INSTANCE = new ChunkSectionSerializerV8();

    @Override
    public void serialize(ByteBuf buf, SectionBlockLayer[] storage) {
        buf.writeByte(storage.length);

        for (SectionBlockLayer blockStorage : storage) {
            blockStorage.writeToStorage(buf);
        }
    }

    @Override
    public SectionBlockLayer[] deserialize(ByteBuf buf, LevelChunkBuilder builder) {
        int storageCount = buf.readUnsignedByte();
        SectionBlockLayer[] storage = new SectionBlockLayer[Math.max(storageCount, 2)];

        for (int i = 0; i < storage.length; i++) {
            storage[i] = i < storageCount ? SectionBlockLayer.readFromStorage(buf) : new SectionBlockLayer();
        }
        return storage;
    }
}
