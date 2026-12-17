package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

/**
 * Keeps a banner's color in its damage value. Its tag holds only the type and patterns.
 */
public class BannerSerializer extends DefaultItemSerializer {

    @Override
    public int getAuxValue(ItemStack item) {
        return item.getOrDefault(ItemDataComponents.COLOR, DyeColor.BLACK).getDyeId();
    }

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag) {
        super.serialize(item, tag);
        if (!tag.containsKey("Type")) {
            tag.putInt("Type", 0);
        }
    }

    @Override
    public void deserialize(Identifier id, short meta, ItemStackBuilder builder, NbtMap tag) {
        builder.setData(ItemDataComponents.COLOR, DyeColor.byDyeId(meta));
        super.deserialize(id, meta, builder, tag);
    }
}
