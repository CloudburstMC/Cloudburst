package org.cloudburstmc.server.item.data.serializer;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

/**
 * Serializes the base color of a shield's banner design.
 */
public class BaseColorSerializer implements ItemDataComponentSerializer<DyeColor> {

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag, DyeColor value) {
        tag.putInt("Base", value.getDyeId());
    }

    @Override
    public @Nullable DyeColor deserialize(Identifier id, NbtMap tag) {
        return tag.containsKey("Base") ? DyeColor.byDyeId(tag.getInt("Base")) : null;
    }
}
