package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.nbt.NbtMapBuilder;

/**
 * Gives a decorated shield's tag its type even when it is the default, since that tag always carries one.
 */
public class ShieldSerializer extends DefaultItemSerializer {

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag) {
        super.serialize(item, tag);
        if (item.has(ItemDataComponents.BASE_COLOR) && !tag.containsKey("Type")) {
            tag.putInt("Type", 0);
        }
    }
}
