package org.cloudburstmc.server.level.chunk.system;

import com.google.common.base.Preconditions;
import net.daporkchop.lib.random.impl.FastPRandom;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.generator.Generator;

import java.util.random.RandomGenerator;

/**
 * Runs a level generator's steps on chunks the calling task owns.
 */
public class GenerationSteps {

    private final Generator generator;

    public GenerationSteps(Generator generator) {
        this.generator = Preconditions.checkNotNull(generator, "generator");
    }

    /**
     * Shapes the terrain of a chunk.
     */
    public void generate(LevelChunk chunk) {
        if (chunk.isGenerated()) {
            return;
        }

        RandomGenerator random = new FastPRandom(chunk.getX() * 3053330778986901431L ^ chunk.getZ() * 1517227374085824433L ^ chunk.getLevel().getSeed());
        this.generator.generate(random, chunk, chunk.getX(), chunk.getZ());
        chunk.advanceGenerationStatus(ChunkGenerationStatus.GENERATED);
    }

    /**
     * Places features over the chunk and its generated neighbors.
     *
     * @param region the chunk and its eight neighbors, centred on the chunk
     */
    public void populate(LevelChunk chunk, LevelChunk[] region) {
        if (chunk.isPopulated()) {
            return;
        }

        for (LevelChunk regionChunk : region) {
            Preconditions.checkState(regionChunk.isGenerated(), "Chunk %s,%s was used for population before being generated", regionChunk.getX(), regionChunk.getZ());
        }

        RandomGenerator random = new FastPRandom(chunk.getX() * 6169336838570288771L ^ chunk.getZ() * 1173358236373774883L ^ chunk.getLevel().getSeed());
        this.generator.populate(random, new ChunkRegion(chunk, region, chunk.getLevel().getSeed()), chunk.getX(), chunk.getZ());
        chunk.advanceGenerationStatus(ChunkGenerationStatus.POPULATED);
    }

    /**
     * Runs the generator's last pass over the chunk and its populated neighbors.
     *
     * @param region the chunk and its eight neighbors, centred on the chunk
     */
    public void finish(LevelChunk chunk, LevelChunk[] region) {
        if (chunk.isFinished()) {
            return;
        }

        for (LevelChunk regionChunk : region) {
            Preconditions.checkState(regionChunk.isPopulated(), "Chunk %s,%s was used for finishing before being populated", regionChunk.getX(), regionChunk.getZ());
        }

        RandomGenerator random = new FastPRandom(chunk.getX() * 9050650275199519859L ^ chunk.getZ() * 5251710924988638743L ^ chunk.getLevel().getSeed());
        this.generator.finish(random, new ChunkRegion(chunk, region, chunk.getLevel().getSeed()), chunk.getX(), chunk.getZ());
        chunk.advanceGenerationStatus(ChunkGenerationStatus.FINISHED);
    }
}
