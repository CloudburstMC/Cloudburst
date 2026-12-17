package org.cloudburstmc.server.item.serializer;

import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.BannerType;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BannerSerializerTest {

    private static final List<BannerPattern> PATTERNS = List.of(
            new BannerPattern(BannerPattern.Type.PATTERN_BOTTOM_STRIPE, DyeColor.RED),
            new BannerPattern(BannerPattern.Type.PATTERN_CREEPER, DyeColor.BLACK));

    @Test
    void theColorIsTheDamageValue() {
        BannerSerializer serializer = new BannerSerializer();
        for (DyeColor color : List.of(DyeColor.WHITE, DyeColor.RED, DyeColor.BLACK)) {
            ItemStack item = ItemStack.builder(ItemTypes.BANNER).setData(ItemDataComponents.COLOR, color).build();

            assertEquals(color.getDyeId(), serializer.getAuxValue(item));

            ItemStackBuilder restored = ItemStack.builder(ItemTypes.BANNER);
            serializer.deserialize(ItemTypes.BANNER.getId(), (short) color.getDyeId(), restored, NbtMap.EMPTY);
            assertSame(color, restored.build().get(ItemDataComponents.COLOR));
        }
    }

    @Test
    void aPlainBannerTagHoldsOnlyItsType() {
        ItemStack item = ItemStack.builder(ItemTypes.BANNER).setData(ItemDataComponents.COLOR, DyeColor.YELLOW).build();

        assertEquals(NbtMap.builder().putInt("Type", 0).build(), serialize(item));
        assertEquals(item, roundTrip(item));
    }

    @Test
    void aPatternedBannerTagHoldsItsTypeAndPatternsButNotItsColor() {
        ItemStack item = ItemStack.builder(ItemTypes.BANNER)
                .setData(ItemDataComponents.COLOR, DyeColor.LIME)
                .setData(ItemDataComponents.BANNER_PATTERNS, PATTERNS).build();
        NbtMap tag = serialize(item);

        assertEquals(0, tag.getInt("Type"));
        assertEquals(2, tag.getList("Patterns", NbtType.COMPOUND).size());
        assertFalse(tag.containsKey("Base"));
        assertEquals(item, roundTrip(item));
    }

    @Test
    void anOminousBannerKeepsItsType() {
        ItemStack item = ItemStack.builder(ItemTypes.BANNER)
                .setData(ItemDataComponents.COLOR, DyeColor.WHITE)
                .setData(ItemDataComponents.BANNER_TYPE, BannerType.OMINOUS).build();

        assertEquals(1, serialize(item).getInt("Type"));
        assertEquals(item, roundTrip(item));
    }

    @Test
    void anEmptyPatternListReadsAsAPlainBanner() {
        NbtMap tag = NbtMap.builder().putInt("Type", 0).putList("Patterns", NbtType.COMPOUND, List.of()).build();
        ItemStackBuilder restored = ItemStack.builder(ItemTypes.BANNER);
        new BannerSerializer().deserialize(ItemTypes.BANNER.getId(), (short) DyeColor.RED.getDyeId(), restored, tag);

        assertEquals(ItemStack.builder(ItemTypes.BANNER).setData(ItemDataComponents.COLOR, DyeColor.RED).build(),
                restored.build());
    }

    private static NbtMap serialize(ItemStack item) {
        NbtMapBuilder tag = NbtMap.builder();
        new BannerSerializer().serialize(item, tag);
        return tag.build();
    }

    private static ItemStack roundTrip(ItemStack item) {
        BannerSerializer serializer = new BannerSerializer();
        ItemStackBuilder restored = ItemStack.builder(ItemTypes.BANNER);
        serializer.deserialize(ItemTypes.BANNER.getId(), (short) serializer.getAuxValue(item), restored, serialize(item));
        return restored.build();
    }
}
