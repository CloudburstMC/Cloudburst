package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShieldSerializerTest {

    @Test
    void aPlainShieldHasNoDesign() {
        NbtMap tag = serialize(ItemStack.from(ItemTypes.SHIELD));

        assertFalse(tag.containsKey("Base"));
        assertFalse(tag.containsKey("Type"));
    }

    @Test
    void aShieldDecoratedWithAPlainBannerWritesItsBaseAndType() {
        ItemStack shield = ItemStack.builder(ItemTypes.SHIELD).setData(ItemDataComponents.BASE_COLOR, DyeColor.BLACK).build();
        NbtMap tag = serialize(shield);

        assertEquals(DyeColor.BLACK.getDyeId(), tag.getInt("Base"));
        assertEquals(0, tag.getInt("Type"));
        assertFalse(tag.containsKey("Patterns"));
        assertSame(DyeColor.BLACK, deserialize(tag).get(ItemDataComponents.BASE_COLOR));
    }

    @Test
    void aPatternedShieldRoundTrips() {
        List<BannerPattern> patterns = List.of(new BannerPattern(BannerPattern.Type.PATTERN_TOP_LEFT_CORNER, DyeColor.BLACK));
        ItemStack shield = ItemStack.builder(ItemTypes.SHIELD)
                .setData(ItemDataComponents.BASE_COLOR, DyeColor.YELLOW)
                .setData(ItemDataComponents.BANNER_PATTERNS, patterns).build();
        NbtMap tag = serialize(shield);

        assertEquals(DyeColor.YELLOW.getDyeId(), tag.getInt("Base"));
        assertEquals(1, tag.getList("Patterns", NbtType.COMPOUND).size());
        ItemStack restored = deserialize(tag);
        assertSame(DyeColor.YELLOW, restored.get(ItemDataComponents.BASE_COLOR));
        assertEquals(patterns, restored.get(ItemDataComponents.BANNER_PATTERNS));
    }

    private static NbtMap serialize(ItemStack item) {
        NbtMapBuilder tag = NbtMap.builder();
        new ShieldSerializer().serialize(item, tag);
        return tag.build();
    }

    private static ItemStack deserialize(NbtMap tag) {
        ItemStackBuilder restored = ItemStack.builder(ItemTypes.SHIELD);
        new ShieldSerializer().deserialize(ItemTypes.SHIELD.getId(), (short) 0, restored, tag);
        return restored.build();
    }
}
