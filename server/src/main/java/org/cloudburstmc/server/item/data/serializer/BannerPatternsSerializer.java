package org.cloudburstmc.server.item.data.serializer;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.nbt.codec.BannerPatternsCodec;

import java.util.List;

/**
 * Serializes the pattern layers of a banner or shield.
 */
public class BannerPatternsSerializer implements ItemDataComponentSerializer<List<BannerPattern>> {

    private static final BannerPatternsCodec CODEC = new BannerPatternsCodec();

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag, List<BannerPattern> value) {
        if (!value.isEmpty()) {
            tag.put("Patterns", CODEC.toNbt(value));
        }
    }

    @Override
    public @Nullable List<BannerPattern> deserialize(Identifier id, NbtMap tag) {
        Object patterns = tag.get("Patterns");
        if (patterns == null) {
            return null;
        }

        List<BannerPattern> layers = CODEC.fromNbt(patterns);
        return layers.isEmpty() ? null : List.copyOf(layers);
    }
}
