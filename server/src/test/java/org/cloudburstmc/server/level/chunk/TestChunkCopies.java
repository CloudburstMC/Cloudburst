package org.cloudburstmc.server.level.chunk;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.level.chunk.ChunkSection;
import org.cloudburstmc.server.level.light.ChunkLight;
import org.cloudburstmc.server.level.light.LightChannel;
import org.cloudburstmc.server.level.light.SectionLight;

import java.util.List;

/**
 * Copies chunks with independent section storage and light arrays.
 */
@UtilityClass
public class TestChunkCopies {

    /**
     * Copies each chunk with independent section storage and light arrays.
     * Immutable block states are shared.
     *
     * @param chunks the chunks to copy
     * @return the copies keyed by {@code LevelChunk.key}
     */
    public static Long2ObjectMap<LevelChunk> copy(Long2ObjectMap<LevelChunk> chunks) {
        Long2ObjectMap<LevelChunk> copies = new Long2ObjectOpenHashMap<>(chunks.size());

        for (Long2ObjectMap.Entry<LevelChunk> entry : chunks.long2ObjectEntrySet()) {
            LevelChunk chunk = entry.getValue();
            copies.put(entry.getLongKey(), copy(chunk));
        }

        return copies;
    }

    private static LevelChunk copy(LevelChunk chunk) {
        ChunkSection[] sections = chunk.getSections();
        LevelChunkSection[] copied = new LevelChunkSection[sections.length];

        for (int i = 0; i < sections.length; i++) {
            copied[i] = sections[i] == null ? null : ((LevelChunkSection) sections[i]).copy();
        }

        LevelChunk copy = new LevelChunk(chunk.getX(), chunk.getZ(), chunk.getLevel(), copied, chunk.getHeightMap(),
                chunk.getGenerationStatus(), null, List.of());
        copyLight(chunk.getLight(), copy.getLight());
        return copy;
    }

    private static void copyLight(ChunkLight from, ChunkLight into) {
        for (LightChannel channel : LightChannel.values()) {
            for (int i = 0; i < from.sectionCount(); i++) {
                SectionLight source = from.section(channel, i);
                SectionLight target = into.section(channel, i);
                int first = source.get(0);
                if (source.isUniform(first)) {
                    target.fill(first);
                    continue;
                }

                for (int index = 0; index < LevelChunkSection.SIZE; index++) {
                    target.set(index, source.get(index));
                }
            }
        }
    }
}
