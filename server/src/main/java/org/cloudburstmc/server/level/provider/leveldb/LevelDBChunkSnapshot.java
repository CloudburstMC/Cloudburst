package org.cloudburstmc.server.level.provider.leveldb;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.light.ChunkLight;

import java.util.List;

/**
 * What a chunk save stores, copied on the server thread so a chunk worker can encode it while the chunk keeps
 * changing.
 *
 * @param minSectionY   the Y of the first section
 * @param sections      copies of the chunk's sections, with null where a section was never created
 * @param light         a copy of the chunk's light, or null when its light may not be saved
 * @param blockEntities the tags of the chunk's block entities
 * @param entities      the tags of the chunk's saved entities
 * @param pendingTicks  the chunk's scheduled ticks, or null to keep the stored ones
 */
public record LevelDBChunkSnapshot(int chunkX, int chunkZ, int minSectionY, LevelChunkSection[] sections,
                                   @Nullable ChunkLight light, ChunkGenerationStatus generationStatus,
                                   List<NbtMap> blockEntities, List<NbtMap> entities, @Nullable NbtMap pendingTicks) {
}
