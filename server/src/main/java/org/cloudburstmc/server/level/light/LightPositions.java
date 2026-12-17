package org.cloudburstmc.server.level.light;

import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.level.chunk.LevelChunk;

/**
 * Packs block coordinates for lighting and maps chunk-local changes to absolute positions.
 * Horizontal coordinates use signed 26-bit values and y uses a signed 12-bit value.
 * Coordinates outside those ranges wrap.
 */
@UtilityClass
public class LightPositions {

    /**
     * Packs a block position into a long.
     *
     * @param x the block x
     * @param y the block y
     * @param z the block z
     * @return the packed position
     */
    public static long pack(int x, int y, int z) {
        return ((long) x << 38) | ((z & 0x3FFFFFFL) << 12) | (y & 0xFFFL);
    }

    /**
     * Returns the block x of a packed position.
     *
     * @param packed the packed position
     * @return the block x
     */
    public static int x(long packed) {
        return (int) (packed >> 38);
    }

    /**
     * Returns the block y of a packed position.
     *
     * @param packed the packed position
     * @return the block y
     */
    public static int y(long packed) {
        return (int) (packed << 52 >> 52);
    }

    /**
     * Returns the block z of a packed position.
     *
     * @param packed the packed position
     * @return the block z
     */
    public static int z(long packed) {
        return (int) (packed << 26 >> 38);
    }

    /**
     * Converts queued chunk-local block keys into packed light positions.
     * Both block layers address the same light position.
     *
     * @param queue     block keys grouped by chunk key
     * @param minHeight the level's lowest valid y
     * @return the packed light positions
     */
    public static LongArrayList collectChanges(Long2ObjectMap<IntSet> queue, int minHeight) {
        LongArrayList changed = new LongArrayList();

        for (Long2ObjectMap.Entry<IntSet> entry : queue.long2ObjectEntrySet()) {
            long chunkKey = entry.getLongKey();

            for (int blockKey : entry.getValue()) {
                changed.add(LevelChunk.lightPosition(chunkKey, blockKey, minHeight));
            }
        }

        return changed;
    }

    /**
     * Visits the four outer chunk borders over {@code [fromY, toY)}, one 16-high section of one side at a time,
     * skipping each side's section that {@code include} rejects. The direction given to {@code border} points from
     * each visited cell into the chunk.
     *
     * @param chunkX    the chunk x
     * @param chunkZ    the chunk z
     * @param fromY     the lowest visited y
     * @param toY       one past the highest visited y
     * @param minHeight the lowest y of the level, where sections start
     * @param include   given a position inside the neighboring section, whether to visit that side of it
     * @param border    the visitor
     */
    public static void forNeighbourBorder(int chunkX, int chunkZ, int fromY, int toY, int minHeight, SectionFilter include, NeighbourBorder border) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;

        for (int sectionY = minHeight + Math.floorDiv(fromY - minHeight, 16) * 16; sectionY < toY; sectionY += 16) {
            int lowY = Math.max(fromY, sectionY);
            int highY = Math.min(toY, sectionY + 16);
            borderSide(minX - 1, minZ, 0, 1, Direction.EAST, lowY, highY, include, border);
            borderSide(minX + 16, minZ, 0, 1, Direction.WEST, lowY, highY, include, border);
            borderSide(minX, minZ - 1, 1, 0, Direction.SOUTH, lowY, highY, include, border);
            borderSide(minX, minZ + 16, 1, 0, Direction.NORTH, lowY, highY, include, border);
        }
    }

    private static void borderSide(int startX, int startZ, int stepX, int stepZ, Direction intoChunk, int lowY, int highY, SectionFilter include, NeighbourBorder border) {
        if (!include.includes(startX, lowY, startZ)) {
            return;
        }

        for (int y = lowY; y < highY; y++) {
            for (int i = 0; i < 16; i++) {
                border.outside(startX + i * stepX, y, startZ + i * stepZ, intoChunk);
            }
        }
    }

    /**
     * Decides whether to visit one side of a neighboring section, given a position inside it.
     */
    @FunctionalInterface
    public interface SectionFilter {
        boolean includes(int x, int y, int z);
    }

    /**
     * Visits a border cell using absolute coordinates and its inward direction.
     */
    @FunctionalInterface
    public interface NeighbourBorder {
        void outside(int x, int y, int z, Direction intoChunk);
    }
}
