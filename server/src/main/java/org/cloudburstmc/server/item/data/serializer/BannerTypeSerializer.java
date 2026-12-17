package org.cloudburstmc.server.item.data.serializer;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.BannerType;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

/**
 * Serializes a banner or shield's {@link BannerType}. The default reads as absent, so plain items stack.
 */
public class BannerTypeSerializer implements ItemDataComponentSerializer<BannerType> {

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag, BannerType value) {
        tag.putInt("Type", value.getId());
    }

    @Override
    public @Nullable BannerType deserialize(Identifier id, NbtMap tag) {
        BannerType type = BannerType.byId(tag.getInt("Type", BannerType.DEFAULT.getId()));
        return type == BannerType.DEFAULT ? null : type;
    }
}
