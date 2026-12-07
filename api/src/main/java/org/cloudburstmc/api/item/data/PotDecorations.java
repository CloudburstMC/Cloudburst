package org.cloudburstmc.api.item.data;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;

/**
 * The item shown on each side of a decorated pot. An empty side shows a plain face.
 *
 * @param back  the item on the back side, or null for an empty side
 * @param left  the item on the left side, or null for an empty side
 * @param right the item on the right side, or null for an empty side
 * @param front the item on the front side, or null for an empty side
 */
public record PotDecorations(@Nullable ItemType back, @Nullable ItemType left, @Nullable ItemType right, @Nullable ItemType front) {

    /**
     * A pot with four empty sides.
     */
    public static final PotDecorations EMPTY = new PotDecorations(null, null, null, null);

    /**
     * A pot with a brick on every side, as crafted from four bricks.
     */
    public static final PotDecorations ALL_BRICK = new PotDecorations(ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK);

    /**
     * Returns whether every side is empty.
     *
     * @return whether the pot has no decorations
     */
    public boolean isEmpty() {
        return this.equals(EMPTY);
    }
}
