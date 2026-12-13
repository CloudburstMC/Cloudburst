package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.data.CloudCushionData;
import org.cloudburstmc.server.nbt.ServerNbt;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CushionDataTest {

    @Test
    void everyColorHasADistinctCushionItem() {
        Set<ItemType> items = new HashSet<>();
        for (DyeColor color : DyeColor.values()) {
            ItemType item = VanillaCushions.ITEMS.get(color);
            assertNotNull(item, color.toString());
            assertTrue(items.add(item));
            assertEquals("minecraft:" + color.getName() + "_cushion", item.getId().toString());
        }
    }

    @Test
    void eachColorSurvivesAnNbtRoundTripInDyeOrder() {
        for (DyeColor color : DyeColor.values()) {
            CloudCushionData data = new CloudCushionData();
            data.setColor(color);

            NbtMap tag = ServerNbt.MAPPER.write(data);
            CloudCushionData restored = ServerNbt.MAPPER.read(tag, CloudCushionData.class);

            assertEquals(color.getDyeId(), tag.getInt("Color"));
            assertSame(color, restored.getColor());
        }
    }
}
