package org.cloudburstmc.server.level.tree;

/**
 * Horizontal clearance radii for the bottom, middle and top of a tree.
 *
 * @param lowerLimit           height of the bottom section, in blocks
 * @param upperLimit           height of the top section, in blocks
 * @param lowerRadius          radius checked in the bottom section
 * @param middleRadius         radius checked between the bottom and top sections
 * @param upperRadius          radius checked in the top section
 * @param minimumClippedHeight minimum shortened tree height, or a negative value to disallow shortening
 */
public record TreeClearance(int lowerLimit, int upperLimit, int lowerRadius, int middleRadius, int upperRadius, int minimumClippedHeight) {

    public static TreeClearance twoLayers(int limit, int lower, int upper) {
        return new TreeClearance(limit, 0, lower, upper, upper, -1);
    }

    public int radius(int height, int y) {
        if (y < this.lowerLimit) {
            return this.lowerRadius;
        }

        return y >= height - this.upperLimit ? this.upperRadius : this.middleRadius;
    }
}
