package org.cloudburstmc.server.level.chunk;

import com.google.common.base.Preconditions;
import lombok.Getter;
import lombok.Setter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.server.level.light.ChunkLight;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects persisted chunk state before constructing a {@link LevelChunk}.
 */
public final class LevelChunkBuilder {

    @Getter
    private final int x;
    @Getter
    private final int z;
    @Getter
    private final Level level;

    private final List<LevelChunkLoadTask> loadTasks = new ArrayList<>();
    private LevelChunkSection[] sections;
    private int[] heightMap;
    private ChunkGenerationStatus generationStatus = ChunkGenerationStatus.NEW;
    private @Nullable ChunkLight light;
    @Setter
    @Getter
    private int storageVersion = -1;
    private boolean dirty;

    public LevelChunkBuilder(int x, int z, Level level) {
        this.x = x;
        this.z = z;
        this.level = Preconditions.checkNotNull(level, "level");
    }

    public void setSections(LevelChunkSection[] sections) {
        this.sections = Preconditions.checkNotNull(sections, "sections");
    }

    public void setHeightMap(int[] heightMap) {
        this.heightMap = Preconditions.checkNotNull(heightMap, "heightMap");
    }

    public void setGenerationStatus(ChunkGenerationStatus generationStatus) {
        this.generationStatus = Preconditions.checkNotNull(generationStatus, "generationStatus");
    }

    /**
     * Sets light read from storage. It is used only when the chunk is finished.
     */
    public void setLight(ChunkLight light) {
        this.light = Preconditions.checkNotNull(light, "light");
    }

    public void addLoadTask(LevelChunkLoadTask loadTask) {
        this.loadTasks.add(Preconditions.checkNotNull(loadTask, "loadTask"));
    }

    public void markDirty() {
        this.dirty = true;
    }

    public LevelChunk build() {
        Preconditions.checkState(this.sections != null, "sections were not provided");
        Preconditions.checkState(this.heightMap != null, "height map was not provided");

        LevelChunk chunk = new LevelChunk(
                this.x, this.z, this.level, this.sections, this.heightMap,
                this.generationStatus, this.generationStatus == ChunkGenerationStatus.FINISHED ? this.light : null,
                this.loadTasks
        );

        if (this.dirty) {
            chunk.markDirty();
        }

        return chunk;
    }
}
