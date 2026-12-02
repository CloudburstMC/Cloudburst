package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.math.vector.Vector3i;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * Square layers of blocks centered below an origin, from the top layer down.
 */
public class LayeredBlockPattern {

    private final List<Cell> cells;
    private final int layers;

    private LayeredBlockPattern(List<Cell> cells, int layers) {
        this.cells = cells;
        this.layers = layers;
    }

    public static LayeredBlockPattern solidSquares(int... widths) {
        int[] sizes = widths.clone();
        if (Arrays.stream(sizes).anyMatch(width -> width <= 0 || width % 2 == 0 || width > 255)) {
            throw new IllegalArgumentException("Layer widths must be positive odd numbers at most 255");
        }

        List<Cell> cells = new ArrayList<>();
        for (int layer = 0; layer < sizes.length; layer++) {
            int radius = sizes[layer] / 2;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    cells.add(new Cell(Vector3i.from(x, -layer - 1, z), layer + 1));
                }
            }
        }

        return new LayeredBlockPattern(List.copyOf(cells), sizes.length);
    }

    public int completedLayers(Vector3i origin, int minimumY, Predicate<Vector3i> matches) {
        int availableLayers = (int) Math.clamp((long) origin.getY() - minimumY, 0, this.layers);
        for (Cell cell : this.cells) {
            if (cell.layer() > availableLayers) {
                return availableLayers;
            }

            if (!matches.test(origin.add(cell.offset()))) {
                return cell.layer() - 1;
            }
        }

        return this.layers;
    }

    private record Cell(Vector3i offset, int layer) {
    }
}
