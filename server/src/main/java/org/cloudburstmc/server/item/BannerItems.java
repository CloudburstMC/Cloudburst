package org.cloudburstmc.server.item;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.BannerType;

import java.util.List;

@UtilityClass
public class BannerItems {

    /**
     * Returns whether the banner or shield has neither a type nor patterns.
     */
    public static boolean isPlain(ItemStack item) {
        return !item.has(ItemDataComponents.BANNER_TYPE) && !item.has(ItemDataComponents.BANNER_PATTERNS);
    }

    /**
     * Sets the type and patterns of a banner or shield. The default type and an empty pattern list are left off, so
     * a plain item stacks with others of its color.
     */
    public static void setDesign(ItemStackBuilder builder, BannerType type, List<BannerPattern> patterns) {
        if (type == BannerType.DEFAULT) {
            builder.removeData(ItemDataComponents.BANNER_TYPE);
        } else {
            builder.setData(ItemDataComponents.BANNER_TYPE, type);
        }

        if (patterns.isEmpty()) {
            builder.removeData(ItemDataComponents.BANNER_PATTERNS);
        } else {
            builder.setData(ItemDataComponents.BANNER_PATTERNS, List.copyOf(patterns));
        }
    }
}
