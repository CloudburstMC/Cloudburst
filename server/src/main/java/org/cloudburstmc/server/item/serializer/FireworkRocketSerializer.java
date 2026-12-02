package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.FireworkData;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;

import java.util.List;

public class FireworkRocketSerializer extends DefaultItemSerializer {
    public static NbtMap serializeFireworks(FireworkData data) {
        return NbtMap.builder()
                .putByte("Flight", data == null ? (byte) 1 : data.flightLevel())
                .putList("Explosions", NbtType.COMPOUND, data == null ? List.of()
                        : data.explosions().stream().map(FireworkExplosionCodec::encode).toList())
                .build();
    }

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag) {
        super.serialize(item, tag);
        tag.putCompound("Fireworks", serializeFireworks(item.get(ItemDataComponents.FIREWORK_DATA)));
    }

    @Override
    public void deserialize(Identifier id, short meta, ItemStackBuilder builder, NbtMap tag) {
        super.deserialize(id, meta, builder, tag);
        NbtMap fireworks = tag.getCompound("Fireworks");
        if (fireworks == null || fireworks.isEmpty()) {
            return;
        }
        FireworkData data = new FireworkData(fireworks.getList("Explosions", NbtType.COMPOUND).stream()
                .map(explosion -> FireworkExplosionCodec.decode(explosion, 0)).toList(),
                fireworks.getByte("Flight", (byte) 0));
        builder.setData(ItemDataComponents.FIREWORK_DATA, data);
    }
}
