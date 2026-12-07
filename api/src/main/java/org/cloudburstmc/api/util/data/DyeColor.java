package org.cloudburstmc.api.util.data;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;

import java.util.Map;

/**
 * The sixteen dye colors.
 */
public enum DyeColor {
    WHITE("white", 0xFFF0F0F0),
    ORANGE("orange", 0xFFF9801D),
    MAGENTA("magenta", 0xFFC74EBD),
    LIGHT_BLUE("light_blue", 0xFF3AB3DA),
    YELLOW("yellow", 0xFFFED83D),
    LIME("lime", 0xFF80C71F),
    PINK("pink", 0xFFF38BAA),
    GRAY("gray", 0xFF474F52),
    LIGHT_GRAY("light_gray", 0xFF9D9D97),
    CYAN("cyan", 0xFF169C9C),
    PURPLE("purple", 0xFF8932B8),
    BLUE("blue", 0xFF3C44AA),
    BROWN("brown", 0xFF835432),
    GREEN("green", 0xFF5E7C16),
    RED("red", 0xFFB02E26),
    BLACK("black", 0xFF000000);

    private static final DyeColor[] BY_ID = values();
    private static final int MAX_ID = BY_ID.length - 1;

    private final String name;
    private final int textColor;

    DyeColor(String name, int textColor) {
        this.name = name;
        this.textColor = textColor;
    }

    /**
     * Returns the id of this color, from {@code 0} for white to {@code 15} for black. Wool, sheep
     * and beds store this id.
     *
     * @return the id
     */
    public int getId() {
        return this.ordinal();
    }

    /**
     * Returns the dye id of this color, from {@code 0} for black to {@code 15} for white. Banners
     * and fireworks store this id.
     *
     * @return the dye id
     */
    public int getDyeId() {
        return MAX_ID - this.ordinal();
    }

    /**
     * Returns the lowercase name of this color, such as {@code light_gray}.
     *
     * @return the name
     */
    public String getName() {
        return this.name;
    }

    /**
     * Returns the color of sign text dyed with this color.
     *
     * @return the color as ARGB
     */
    public int getTextColor() {
        return this.textColor;
    }

    /**
     * Returns the color with an id.
     *
     * @param id the id, from {@code 0} for white to {@code 15} for black
     * @return the color, or white when the id is out of range
     */
    public static DyeColor byId(int id) {
        return id >= 0 && id <= MAX_ID ? BY_ID[id] : WHITE;
    }

    /**
     * Returns the color with a dye id.
     *
     * @param dyeId the dye id, from {@code 0} for black to {@code 15} for white
     * @return the color, or white when the dye id is out of range
     */
    public static DyeColor byDyeId(int dyeId) {
        return dyeId >= 0 && dyeId <= MAX_ID ? BY_ID[MAX_ID - dyeId] : WHITE;
    }

    /**
     * Returns the color with a lowercase name.
     *
     * @param name the name, such as {@code light_gray}
     * @return the color, or {@code null} when no color has the name
     */
    public static @Nullable DyeColor byName(String name) {
        for (DyeColor color : BY_ID) {
            if (color.name.equals(name)) {
                return color;
            }
        }

        return null;
    }

    /**
     * Returns the color of a dye item.
     *
     * @param type the item type
     * @return the color, or {@code null} when the item is not a dye
     */
    public static @Nullable DyeColor fromDyeItem(ItemType type) {
        return DyeItems.COLORS.get(type);
    }

    private static final class DyeItems {

        private static final Map<ItemType, DyeColor> COLORS = Map.ofEntries(
                Map.entry(ItemTypes.WHITE_DYE, WHITE),
                Map.entry(ItemTypes.ORANGE_DYE, ORANGE),
                Map.entry(ItemTypes.MAGENTA_DYE, MAGENTA),
                Map.entry(ItemTypes.LIGHT_BLUE_DYE, LIGHT_BLUE),
                Map.entry(ItemTypes.YELLOW_DYE, YELLOW),
                Map.entry(ItemTypes.LIME_DYE, LIME),
                Map.entry(ItemTypes.PINK_DYE, PINK),
                Map.entry(ItemTypes.GRAY_DYE, GRAY),
                Map.entry(ItemTypes.LIGHT_GRAY_DYE, LIGHT_GRAY),
                Map.entry(ItemTypes.CYAN_DYE, CYAN),
                Map.entry(ItemTypes.PURPLE_DYE, PURPLE),
                Map.entry(ItemTypes.BLUE_DYE, BLUE),
                Map.entry(ItemTypes.BROWN_DYE, BROWN),
                Map.entry(ItemTypes.GREEN_DYE, GREEN),
                Map.entry(ItemTypes.RED_DYE, RED),
                Map.entry(ItemTypes.BLACK_DYE, BLACK));
    }
}
