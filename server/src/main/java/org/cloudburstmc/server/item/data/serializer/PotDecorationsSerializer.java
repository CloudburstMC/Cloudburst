package org.cloudburstmc.server.item.data.serializer;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.PotDecorations;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;

public class PotDecorationsSerializer implements ItemDataComponentSerializer<PotDecorations> {

    public static final String TAG = "sherds";

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag, PotDecorations value) {
        if (value.isEmpty()) {
            tag.remove(TAG);
        } else {
            tag.putList(TAG, NbtType.STRING, write(value));
        }
    }

    @Override
    public @Nullable PotDecorations deserialize(Identifier id, NbtMap tag) {
        if (!ItemTypes.DECORATED_POT.getId().equals(id) || !tag.containsKey(TAG, NbtType.LIST)) {
            return null;
        }

        return read(tag.getList(TAG, NbtType.STRING));
    }

    public static List<String> write(PotDecorations value) {
        return List.of(id(value.back()), id(value.left()), id(value.right()), id(value.front()));
    }

    public static PotDecorations read(List<String> ids) {
        return new PotDecorations(side(ids, 0), side(ids, 1), side(ids, 2), side(ids, 3));
    }

    private static String id(@Nullable ItemType side) {
        return (side == null ? ItemTypes.BRICK : side).getId().toString();
    }

    private static ItemType side(List<String> ids, int index) {
        if (index >= ids.size()) {
            return ItemTypes.BRICK;
        }

        return CloudItemRegistry.get().get(Identifier.parse(ids.get(index))).orElse(ItemTypes.BRICK);
    }
}
