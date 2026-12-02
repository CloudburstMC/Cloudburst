package org.cloudburstmc.server.level;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.chunk.CloudChunk;

import java.awt.*;
import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.LongPredicate;
import java.util.stream.IntStream;

/**
 * Spatial operations shared by level ticking and block changes.
 */
@UtilityClass
public class LevelSpatialQueries {

    private static final int[][] CARDINAL_OFFSETS = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};

    public static Color mapColor(int highest, IntFunction<Color> colorAtHeight) {
        return IntStream.iterate(highest, height -> height > 1, height -> height - 1)
                .mapToObj(colorAtHeight)
                .filter(color -> color.getAlpha() != 0)
                .findFirst()
                .orElse(Color.BLACK);
    }

    public static boolean cardinalChunksLoaded(int chunkX, int chunkZ, LongPredicate loaded) {
        for (int[] offset : CARDINAL_OFFSETS) {
            if (!loaded.test(CloudChunk.key(chunkX + offset[0], chunkZ + offset[1]))) {
                return false;
            }
        }

        return true;
    }

    public static void wakeEntities(Vector3i changedBlock, Function<BoundingBox, ? extends Collection<Entity>> lookup, Consumer<Entity> schedule) {
        BoundingBox affected = new BoundingBox(changedBlock.sub(1, 1, 1), changedBlock.add(1, 1, 1));
        lookup.apply(affected).forEach(schedule);
    }

    public record Column(int chunkX, int chunkZ, int localX, int localZ) {

        static Column at(int worldX, int worldZ) {
            return new Column(Math.floorDiv(worldX, 16), Math.floorDiv(worldZ, 16), Math.floorMod(worldX, 16), Math.floorMod(worldZ, 16));
        }
    }
}
