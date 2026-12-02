package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.FireworkData;
import org.cloudburstmc.api.util.data.FireworkData.Explosion;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

import java.util.List;

public class FireworkStarSerializer extends DefaultItemSerializer {
    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag) {
        super.serialize(item, tag);
        FireworkData data = item.get(ItemDataComponents.FIREWORK_DATA);
        if (data == null || data.explosions().isEmpty()) {
            return;
        }
        Explosion first = data.explosions().getFirst();
        tag.putCompound("FireworksItem", FireworkExplosionCodec.encode(first));
        if (first.customColor() != 0) {
            tag.putInt("customColor", first.customColor());
        }
    }

    @Override
    public void deserialize(Identifier id, short meta, ItemStackBuilder builder, NbtMap tag) {
        super.deserialize(id, meta, builder, tag);
        NbtMap explosion = tag.getCompound("FireworksItem");
        if (explosion == null || explosion.isEmpty()) {
            return;
        }
        builder.setData(ItemDataComponents.FIREWORK_DATA, new FireworkData(
                List.of(FireworkExplosionCodec.decode(explosion, tag.getInt("customColor", 0))), (byte) 0));
    }
}
