package org.cloudburstmc.server.level.light;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.server.level.chunk.BlockLayerStorage;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.chunk.SectionBlockLayer;

import java.util.function.LongFunction;

/**
 * The square of chunks one light task may use, resolved once when the task starts so that every block step reads
 * an array slot.
 *
 * <p>Sections are stored by {@link #slot}. A chunk's light sections exist from its creation and are never replaced,
 * so they are resolved here for the whole task. Block layers are resolved too, leaving out any that held no blocks,
 * so the many empty layers cost no reads. A block placed during the task in a layer or section not resolved here
 * reads as air and is reported to the light engine afterward.
 *
 * @param minChunkX    the lowest chunk x of the square
 * @param minChunkZ    the lowest chunk z of the square
 * @param width        the side of the square in chunks
 * @param sectionCount the sections in each chunk
 * @param chunks       the chunks by {@code (x - minChunkX) + (z - minChunkZ) * width}, null where the task may not
 *                     use one
 * @param primary      the primary block layers by slot, null where empty, missing or the chunk is not usable
 * @param secondary    the secondary block layers by slot, null where empty, missing or the chunk is not usable
 * @param blockLight   the block light sections by slot, null where the chunk is not usable
 * @param skyLight     the skylight sections by slot, null where the chunk is not usable
 */
public record LightArea(int minChunkX, int minChunkZ, int width, int sectionCount, @Nullable LevelChunk[] chunks,
                        @Nullable SectionBlockLayer[] primary, @Nullable SectionBlockLayer[] secondary,
                        @Nullable SectionLight[] blockLight,
                        @Nullable SectionLight[] skyLight) {

    /**
     * Resolves the chunks within {@code radius} of a chunk, and their sections.
     *
     * @param lookup returns the chunk for a key, or null when it may not be used
     */
    public static LightArea around(int chunkX, int chunkZ, int radius, LongFunction<LevelChunk> lookup) {
        int width = radius * 2 + 1;
        int columns = width * width;
        LevelChunk[] chunks = new LevelChunk[columns];
        int sectionCount = 0;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                LevelChunk chunk = lookup.apply(LevelChunk.key(chunkX + dx, chunkZ + dz));
                chunks[(dx + radius) + (dz + radius) * width] = chunk;
                if (chunk != null) {
                    sectionCount = chunk.getLight().sectionCount();
                }
            }
        }

        SectionBlockLayer[] primary = new SectionBlockLayer[columns * sectionCount];
        SectionBlockLayer[] secondary = new SectionBlockLayer[columns * sectionCount];
        SectionLight[] blockLight = new SectionLight[columns * sectionCount];
        SectionLight[] skyLight = new SectionLight[columns * sectionCount];

        for (int column = 0; column < columns; column++) {
            LevelChunk chunk = chunks[column];
            if (chunk == null) {
                continue;
            }

            ChunkLight light = chunk.getLight();
            for (int sectionY = 0; sectionY < sectionCount; sectionY++) {
                int slot = column + sectionY * columns;

                LevelChunkSection section = chunk.getSection(sectionY);
                if (section != null) {
                    primary[slot] = filled(section, BlockLayer.PRIMARY);
                    secondary[slot] = filled(section, BlockLayer.SECONDARY);
                }

                blockLight[slot] = light.section(LightChannel.BLOCK, sectionY);
                skyLight[slot] = light.section(LightChannel.SKY, sectionY);
            }
        }

        return new LightArea(chunkX - radius, chunkZ - radius, width, sectionCount, chunks, primary, secondary, blockLight, skyLight);
    }

    private static @Nullable SectionBlockLayer filled(LevelChunkSection section, BlockLayer layer) {
        SectionBlockLayer[] layers = section.getBlockLayers();
        int index = BlockLayerStorage.index(layer);
        return index < layers.length && !layers[index].isEmpty() ? layers[index] : null;
    }

    /**
     * Returns the chunk at these chunk coordinates, or null when it is outside the area or not usable.
     */
    public @Nullable LevelChunk chunk(int chunkX, int chunkZ) {
        int x = chunkX - this.minChunkX;
        int z = chunkZ - this.minChunkZ;
        if (x < 0 || z < 0 || x >= this.width || z >= this.width) {
            return null;
        }
        return this.chunks[x + z * this.width];
    }

    /**
     * Returns the array slot of a section, or -1 when it lies outside the area.
     *
     * @param sectionY the section counted up from the level's lowest section
     */
    public int slot(int chunkX, int chunkZ, int sectionY) {
        int x = chunkX - this.minChunkX;
        int z = chunkZ - this.minChunkZ;
        if (x < 0 || z < 0 || x >= this.width || z >= this.width || sectionY < 0 || sectionY >= this.sectionCount) {
            return -1;
        }
        return x + z * this.width + sectionY * this.width * this.width;
    }

    /**
     * Returns the light sections of one channel by slot.
     */
    public @Nullable SectionLight[] light(LightChannel channel) {
        return channel == LightChannel.BLOCK ? this.blockLight : this.skyLight;
    }
}
