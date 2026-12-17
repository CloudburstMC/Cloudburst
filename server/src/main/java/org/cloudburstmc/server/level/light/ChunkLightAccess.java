package org.cloudburstmc.server.level.light;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.chunk.SectionBlockLayer;

/**
 * Light access over the chunks one light task may use.
 *
 * <p>Blocks are read with {@link org.cloudburstmc.server.level.chunk.SectionBlockLayer#getBlockConcurrently}, since
 * the tick thread may be changing them. A block changed during the task is reported to the light engine afterward
 * and lit again then. Light is written to the chunks' {@link ChunkLight}, which belongs to the task. Instances belong
 * to one task and are discarded with it.
 */
public class ChunkLightAccess implements LightAccess {

    private final int minHeight;
    private final int maxHeight;
    private final LightStateCache states;
    private final LightArea area;
    private final @Nullable SectionBlockLayer[] primaryLayers;
    private final @Nullable SectionBlockLayer[] secondaryLayers;
    private final @Nullable SectionLight[] lights;

    /**
     * @param channel   the light channel to read and write
     * @param minHeight the lowest accessible y
     * @param maxHeight one past the highest accessible y
     * @param states    the task's block-state cache
     * @param area      the chunks the task may use
     */
    public ChunkLightAccess(LightChannel channel, int minHeight, int maxHeight, LightStateCache states, LightArea area) {
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.states = states;
        this.area = area;
        this.primaryLayers = area.primary();
        this.secondaryLayers = area.secondary();
        this.lights = area.light(channel);
    }

    @Override
    public int minHeight() {
        return this.minHeight;
    }

    @Override
    public int maxHeight() {
        return this.maxHeight;
    }

    @Override
    public LightStateCache states() {
        return this.states;
    }

    @Override
    public boolean isLoaded(int x, int z) {
        return this.area.chunk(x >> 4, z >> 4) != null;
    }

    @Override
    public BlockState primary(int x, int y, int z) {
        return this.block(this.primaryLayers, x, y, z);
    }

    @Override
    public BlockState secondary(int x, int y, int z) {
        return this.block(this.secondaryLayers, x, y, z);
    }

    @Override
    public int light(int x, int y, int z) {
        SectionLight light = this.sectionLight(x, y, z);
        return light == null ? 0 : light.get(LevelChunkSection.blockIndex(x & 15, (y - this.minHeight) & 15, z & 15));
    }

    @Override
    public void setLight(int x, int y, int z, int light) {
        SectionLight section = this.sectionLight(x, y, z);
        if (section != null) {
            section.set(LevelChunkSection.blockIndex(x & 15, (y - this.minHeight) & 15, z & 15), light);
        }
    }

    @Override
    public boolean isEmptySection(int x, int y, int z) {
        int slot = this.slot(x, y, z);
        return slot == -1 || (this.primaryLayers[slot] == null && this.secondaryLayers[slot] == null);
    }

    @Override
    public void fillSection(int x, int y, int z, int light) {
        SectionLight section = this.sectionLight(x, y, z);
        if (section != null) {
            section.fill(light);
        }
    }

    @Override
    public boolean mayEmitLight(int x, int y, int z) {
        int slot = this.slot(x, y, z);
        if (slot == -1) {
            return false;
        }

        SectionBlockLayer primary = this.primaryLayers[slot];
        SectionBlockLayer secondary = this.secondaryLayers[slot];
        return (primary != null && primary.hasLightEmitters()) || (secondary != null && secondary.hasLightEmitters());
    }

    @Override
    public boolean isUniformLight(int x, int y, int z, int light) {
        SectionLight section = this.sectionLight(x, y, z);
        return section == null ? light == 0 : section.isUniform(light);
    }

    /**
     * Reads a block from one layer, as air where the layer held no blocks when the task started.
     */
    private BlockState block(@Nullable SectionBlockLayer[] layers, int x, int y, int z) {
        int slot = this.slot(x, y, z);
        SectionBlockLayer layer = slot == -1 ? null : layers[slot];
        if (layer == null) {
            return BlockStates.AIR;
        }

        return layer.getBlockConcurrently(LevelChunkSection.blockIndex(x & 15, (y - this.minHeight) & 15, z & 15));
    }

    private @Nullable SectionLight sectionLight(int x, int y, int z) {
        int slot = this.slot(x, y, z);
        return slot == -1 ? null : this.lights[slot];
    }

    /**
     * Returns the area slot of the section holding these coordinates, or -1 when there is none to use: outside the
     * height range or the area.
     */
    private int slot(int x, int y, int z) {
        if (y < this.minHeight || y >= this.maxHeight) {
            return -1;
        }
        return this.area.slot(x >> 4, z >> 4, (y - this.minHeight) >> 4);
    }
}
