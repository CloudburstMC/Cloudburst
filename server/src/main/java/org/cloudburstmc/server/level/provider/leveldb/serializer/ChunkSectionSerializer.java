package org.cloudburstmc.server.level.provider.leveldb.serializer;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.server.level.chunk.LevelChunkBuilder;
import org.cloudburstmc.server.level.chunk.SectionBlockLayer;

interface ChunkSectionSerializer {

    void serialize(ByteBuf buf, SectionBlockLayer[] storage);

    SectionBlockLayer[] deserialize(ByteBuf buf, LevelChunkBuilder builder);
}
