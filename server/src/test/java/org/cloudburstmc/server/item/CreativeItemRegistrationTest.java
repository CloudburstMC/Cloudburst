package org.cloudburstmc.server.item;

import org.cloudburstmc.api.item.*;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.protocol.bedrock.data.inventory.CreativeItemCategory;
import org.cloudburstmc.protocol.bedrock.data.inventory.CreativeItemData;
import org.cloudburstmc.protocol.bedrock.data.inventory.CreativeItemGroup;
import org.cloudburstmc.protocol.bedrock.packet.CreativeContentPacket;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CreativeItemRegistrationTest {

    @BeforeAll
    static void registerBlocks() {
        assertFalse(BlockTestRegistry.get().values().isEmpty());
    }

    @Test
    void appendedEntriesPreserveStackDataAndUseDistinctNetworkIds() {
        CloudItemRegistry registry = CloudItemRegistry.get();
        ItemPalette palette = new ItemPalette();
        palette.registerVanillaCreativeItems();
        List<CreativeItemData> vanilla = palette.getCreativeContentPacket().getContents();
        assertFalse(vanilla.isEmpty());

        ItemStack arrow = ItemStack.from(ItemTypes.ARROW).toBuilder()
                .amount(12)
                .setData(ItemDataComponents.POTION_TYPE, PotionTypes.POISON)
                .build();
        palette.addCreativeItem(arrow, CreativeCategory.ITEMS, "");

        List<CreativeItemData> entries = palette.getCreativeContentPacket().getContents();
        CreativeItemData appended = entries.getLast();

        assertEquals(vanilla.size() + 1, entries.size());
        assertEquals(entries.size(), entries.stream().map(CreativeItemData::getNetId).distinct().count());
        assertEquals(arrow, ItemStackPacketCodec.fromNetwork(appended.getItem()));
        assertTrue(palette.isCreativeItem(registry.getId(ItemTypes.ARROW)));

        CreativeContentPacket packet = palette.getCreativeContentPacket();
        CreativeItemGroup group = packet.getGroups().get(appended.getGroupId());
        assertTrue(group.getName().isEmpty());
        assertSame(appended, palette.getCreativeItem(appended.getNetId()));
        assertNull(palette.getCreativeItem(0));
        assertNull(palette.getCreativeItem(-1));
        assertNull(palette.getCreativeItem(Integer.MAX_VALUE));

        palette.registerVanillaCreativeItems();
        assertEquals(entries.size(), palette.getCreativeContentPacket().getContents().size());
    }

    @Test
    void entriesShareGroupsByCategoryAndName() {
        ItemPalette palette = new ItemPalette();
        palette.addCreativeItem(ItemStack.from(ItemTypes.APPLE), CreativeCategory.NATURE, "");
        palette.addCreativeItem(ItemStack.from(ItemTypes.ARROW), CreativeCategory.EQUIPMENT, "");
        palette.addCreativeItem(ItemStack.from(ItemTypes.BREAD), CreativeCategory.NATURE, "example.food");
        palette.addCreativeItem(ItemStack.from(ItemTypes.CARROT), CreativeCategory.NATURE, "example.food");
        palette.addCreativeItem(ItemStack.from(ItemTypes.COOKIE), CreativeCategory.NATURE, "");

        CreativeContentPacket packet = palette.getCreativeContentPacket();
        List<CreativeItemData> entries = packet.getContents();
        assertEquals(3, packet.getGroups().size());
        assertEquals(entries.get(0).getGroupId(), entries.get(4).getGroupId());
        assertNotEquals(entries.get(0).getGroupId(), entries.get(1).getGroupId());
        assertEquals(entries.get(2).getGroupId(), entries.get(3).getGroupId());

        CreativeItemGroup food = packet.getGroups().get(entries.get(2).getGroupId());
        assertEquals(CreativeItemCategory.NATURE, food.getCategory());
        assertEquals("example.food", food.getName());
        assertEquals(CreativeItemCategory.EQUIPMENT, packet.getGroups().get(entries.get(1).getGroupId()).getCategory());
    }

    @Test
    void appendingInvalidatesTheCreativeContentSnapshot() {
        ItemPalette palette = new ItemPalette();
        CreativeContentPacket before = palette.getCreativeContentPacket();

        palette.addCreativeItem(ItemStack.from(ItemTypes.APPLE), CreativeCategory.NATURE, "");

        CreativeContentPacket after = palette.getCreativeContentPacket();
        assertNotSame(before, after);
        assertTrue(before.getContents().isEmpty());
        assertEquals(1, after.getContents().size());

        after.getContents().clear();
        after.getGroups().clear();
        assertEquals(1, palette.getCreativeContentPacket().getContents().size());
        assertEquals(1, palette.getCreativeContentPacket().getGroups().size());
    }

    @Test
    void creativeEntriesUseBedrockStackLimitsInsteadOfJavaLimits() {
        ItemPalette palette = new ItemPalette();
        palette.registerVanillaCreativeItems();

        for (String id : List.of("minecraft:armor_stand", "minecraft:cake")) {
            CreativeItemData entry = palette.getCreativeContentPacket().getContents().stream()
                    .filter(candidate -> candidate.getItem().getDefinition().getIdentifier().equals(id))
                    .findFirst().orElseThrow();
            ItemStack item = ItemStackPacketCodec.fromNetwork(entry.getItem());
            int limit = CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_MAX_STACK_SIZE)
                    .execute(item);

            assertEquals(64, limit, id);
            ItemStack fullStack = item.withCount(limit);
            assertEquals(fullStack, ItemStackPacketCodec.fromNetwork(ItemStackPacketCodec.toNetwork(fullStack)));
        }
    }
}
