package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.buffer.ByteBuf;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.SectionBlockLayer;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
class ChunkSectionSerializerV1 implements ChunkSectionSerializer {

    static final ChunkSectionSerializer INSTANCE = new ChunkSectionSerializerV1();

    @Override
    public void serialize(ByteBuf buf, SectionBlockLayer[] storage) {
        throw new UnsupportedOperationException();
    }

    @Override
    public SectionBlockLayer[] deserialize(ByteBuf buf, LevelChunkBuilder builder) {
        return new SectionBlockLayer[]{SectionBlockLayer.readFromStorage(buf), new SectionBlockLayer()};
    }
}
