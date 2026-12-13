package org.cloudburstmc.server.entity.misc;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.data.DyeColor;

import java.util.Map;

@UtilityClass
public class VanillaCushions {

    public static final Map<DyeColor, ItemType> ITEMS = Map.ofEntries(
            Map.entry(DyeColor.BLACK, ItemTypes.BLACK_CUSHION),
            Map.entry(DyeColor.BLUE, ItemTypes.BLUE_CUSHION),
            Map.entry(DyeColor.BROWN, ItemTypes.BROWN_CUSHION),
            Map.entry(DyeColor.CYAN, ItemTypes.CYAN_CUSHION),
            Map.entry(DyeColor.GRAY, ItemTypes.GRAY_CUSHION),
            Map.entry(DyeColor.GREEN, ItemTypes.GREEN_CUSHION),
            Map.entry(DyeColor.LIGHT_BLUE, ItemTypes.LIGHT_BLUE_CUSHION),
            Map.entry(DyeColor.LIGHT_GRAY, ItemTypes.LIGHT_GRAY_CUSHION),
            Map.entry(DyeColor.LIME, ItemTypes.LIME_CUSHION),
            Map.entry(DyeColor.MAGENTA, ItemTypes.MAGENTA_CUSHION),
            Map.entry(DyeColor.ORANGE, ItemTypes.ORANGE_CUSHION),
            Map.entry(DyeColor.PINK, ItemTypes.PINK_CUSHION),
            Map.entry(DyeColor.PURPLE, ItemTypes.PURPLE_CUSHION),
            Map.entry(DyeColor.RED, ItemTypes.RED_CUSHION),
            Map.entry(DyeColor.WHITE, ItemTypes.WHITE_CUSHION),
            Map.entry(DyeColor.YELLOW, ItemTypes.YELLOW_CUSHION)
    );
}
