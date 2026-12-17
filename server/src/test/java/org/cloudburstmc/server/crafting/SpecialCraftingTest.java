package org.cloudburstmc.server.crafting;

import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.WrittenBook;
import org.cloudburstmc.api.map.MapScale;
import org.cloudburstmc.api.map.MapView;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.api.util.data.FireworkData;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.item.serializer.FireworkRocketSerializer;
import org.cloudburstmc.server.registry.CloudRecipeRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.cloudburstmc.server.crafting.SpecialRecipeKind.*;
import static org.junit.jupiter.api.Assertions.*;

class SpecialCraftingTest {

    @BeforeAll
    static void initializeBlockRegistry() {
        Objects.requireNonNull(BlockTestRegistry.get());
    }

    @Test
    void rocketFlightUsesOccupiedSlotsAndPreservesBothStarExplosions() {
        CraftingAssembly starCraft = assemble(FIREWORKS,
                ItemStack.from(ItemTypes.GUNPOWDER),
                ItemStack.from(ItemTypes.RED_DYE),
                ItemStack.from(ItemTypes.DIAMOND),
                ItemStack.from(ItemTypes.FIRE_CHARGE));
        ItemStack star = Objects.requireNonNull(starCraft).result();
        FireworkData starData = star.get(ItemDataComponents.FIREWORK_DATA);
        assertNotNull(starData);
        assertTrue(starData.explosions().getFirst().trail());
        assertEquals(FireworkData.Shape.LARGE_BALL, starData.explosions().getFirst().shape());

        CraftingAssembly rocketCraft = assemble(FIREWORKS,
                ItemStack.from(ItemTypes.PAPER), ItemStack.from(ItemTypes.GUNPOWDER, 64),
                ItemStack.from(ItemTypes.GUNPOWDER), star, star);
        ItemStack rocket = Objects.requireNonNull(rocketCraft).result();

        FireworkData rocketData = rocket.get(ItemDataComponents.FIREWORK_DATA);
        assertNotNull(rocketData);
        assertEquals(3, rocket.getCount());
        assertEquals(2, rocketData.flightLevel());
        FireworkData.Explosion explosion = new FireworkData.Explosion(List.of(DyeColor.RED), List.of(), false, true,
                FireworkData.Shape.LARGE_BALL, 0);
        assertEquals(List.of(explosion, explosion), rocketData.explosions());
    }

    @Test
    void rocketPayloadMatchesTheCapturedBlackStarCraft() {
        ItemStack powder = ItemStack.from(ItemTypes.GUNPOWDER);
        ItemStack star = Objects.requireNonNull(assemble(FIREWORKS, powder, ItemStack.from(ItemTypes.BLACK_DYE))).result();
        FireworkData starData = Objects.requireNonNull(star.get(ItemDataComponents.FIREWORK_DATA));
        assertEquals(0xff1d1d21, starData.explosions().getFirst().customColor());

        ItemStack empty = ItemStack.EMPTY;
        ItemStack[][] grid = {
                {star, empty, empty},
                {empty, powder, empty},
                {ItemStack.from(ItemTypes.PAPER), empty, empty}
        };
        CloudRecipeRegistry.CraftingMatch match = CloudRecipeRegistry.get().matchCraftingGrid(grid, id -> null);

        assertNotNull(match);
        ItemStack rocket = match.assembly().result();
        assertEquals(3, rocket.getCount());
        FireworkData rocketData = Objects.requireNonNull(rocket.get(ItemDataComponents.FIREWORK_DATA));
        assertEquals(0, rocketData.explosions().getFirst().customColor());
        NbtMap expectedExplosion = NbtMap.builder()
                .putByteArray("FireworkColor", new byte[]{0})
                .putByteArray("FireworkFade", new byte[0])
                .putByte("FireworkFlicker", (byte) 0)
                .putByte("FireworkTrail", (byte) 0)
                .putByte("FireworkType", (byte) 0)
                .build();
        NbtMap expected = NbtMap.builder()
                .putByte("Flight", (byte) 1)
                .putList("Explosions", NbtType.COMPOUND, List.of(expectedExplosion))
                .build();
        assertEquals(expected, FireworkRocketSerializer.serializeFireworks(rocketData));
    }

    @Test
    void fadeDoesNotAlterTheInputStar() {
        FireworkData.Explosion original = new FireworkData.Explosion(List.of(DyeColor.RED), List.of(), true, false,
                FireworkData.Shape.BURST, 0);
        ItemStack star = ItemStack.from(ItemTypes.FIREWORK_STAR, 4).toBuilder()
                .setData(ItemDataComponents.FIREWORK_DATA, new FireworkData(List.of(original), (byte) 0)).build();

        ItemStack output = Objects.requireNonNull(assemble(FIREWORKS, star, ItemStack.from(ItemTypes.BLUE_DYE))).result();

        FireworkData fadedData = Objects.requireNonNull(output.get(ItemDataComponents.FIREWORK_DATA));
        FireworkData.Explosion faded = fadedData.explosions().getFirst();
        assertEquals(1, output.getCount());
        assertEquals(List.of(DyeColor.RED), faded.colors());
        assertEquals(List.of(DyeColor.BLUE), faded.fades());
        assertTrue(faded.flicker());
        assertEquals(original, Objects.requireNonNull(star.get(ItemDataComponents.FIREWORK_DATA)).explosions().getFirst());
        assertNull(assemble(FIREWORKS, star, ItemStack.from(ItemTypes.BLUE_DYE), ItemStack.from(ItemTypes.STICK)));
    }

    @Test
    void craftingGridDoesNotDyeArmor() {
        CloudRecipeRegistry registry = CloudRecipeRegistry.get();
        ItemStack dye = ItemStack.from(ItemTypes.RED_DYE);
        for (ItemStack armor : List.of(ItemStack.from(ItemTypes.LEATHER_HELMET), ItemStack.from(ItemTypes.WOLF_ARMOR))) {
            ItemStack[][] grid = {
                    {armor, dye, ItemStack.EMPTY},
                    {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY},
                    {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY}
            };

            assertNull(registry.matchCraftingGrid(grid, id -> null), armor.getType().getId().toString());
        }
    }

    @Test
    void duplicatesOnlyMatchingBannerColorsAndRetainsTheOriginal() {
        List<BannerPattern> patterns = List.of(new BannerPattern(BannerPattern.Type.PATTERN_DIAGONAL_CROSS, DyeColor.WHITE));
        ItemStack banner = ItemStack.from(ItemTypes.BANNER).toBuilder()
                .setData(ItemDataComponents.COLOR, DyeColor.RED)
                .setData(ItemDataComponents.BANNER_PATTERNS, patterns).build();
        ItemStack blank = ItemStack.from(ItemTypes.BANNER).toBuilder()
                .setData(ItemDataComponents.COLOR, DyeColor.RED).build();

        CraftingAssembly duplication = Objects.requireNonNull(assemble(BANNER_DUPLICATION, blank, banner));

        assertEquals(banner, duplication.result());
        assertEquals(Map.of(1, banner), duplication.remainders());
        assertNull(assemble(BANNER_DUPLICATION, ItemStack.from(ItemTypes.BANNER), banner));

        ItemStack shield = ItemStack.from(ItemTypes.SHIELD).withDamage(12);
        ItemStack decorated = Objects.requireNonNull(assemble(SHIELD_DECORATION, shield, banner)).result();
        assertEquals(12, decorated.getDamage());
        assertSame(DyeColor.RED, decorated.get(ItemDataComponents.BASE_COLOR));
        assertEquals(patterns, decorated.get(ItemDataComponents.BANNER_PATTERNS));
        assertNull(assemble(SHIELD_DECORATION, decorated, banner));
    }

    @Test
    void clonesBooksWithoutChangingTheSourceGeneration() {
        WrittenBook data = WrittenBook.of(1, "Title", "Author", "", 0, true, List.of());
        ItemStack book = ItemStack.from(ItemTypes.WRITTEN_BOOK).toBuilder()
                .setData(ItemDataComponents.BOOK_DATA, data).build();
        ItemStack writable = ItemStack.from(ItemTypes.WRITABLE_BOOK);

        CraftingAssembly clone = Objects.requireNonNull(assemble(BOOK_CLONING, writable, book, writable));

        assertEquals(2, clone.result().getCount());
        assertEquals(2, Objects.requireNonNull(clone.result().get(ItemDataComponents.BOOK_DATA)).getGeneration());
        assertEquals(book, clone.remainders().get(1));
        assertNull(assemble(BOOK_CLONING, writable, clone.result()));
    }

    @Test
    void repairAppliesTheBonusAndKeepsOnlyCurses() {
        ItemStack first = ItemStack.from(ItemTypes.DIAMOND_SWORD).withDamage(1200).toBuilder()
                .setData(ItemDataComponents.ENCHANTMENTS, Map.of(
                        EnchantmentTypes.VANISHING, new Enchantment(EnchantmentTypes.VANISHING, 1),
                        EnchantmentTypes.SHARPNESS, new Enchantment(EnchantmentTypes.SHARPNESS, 2)))
                .build();
        ItemStack second = ItemStack.from(ItemTypes.DIAMOND_SWORD).withDamage(1200);

        ItemStack result = Objects.requireNonNull(assemble(REPAIR, first, second)).result();

        assertEquals(761, result.getDamage());
        assertEquals(Map.of(EnchantmentTypes.VANISHING, new Enchantment(EnchantmentTypes.VANISHING, 1)),
                result.get(ItemDataComponents.ENCHANTMENTS));
    }

    @Test
    void tippedArrowMatchCopiesThePotionFromTheGrid() {
        ItemStack arrow = ItemStack.from(ItemTypes.ARROW);
        ItemStack potion = ItemStack.from(ItemTypes.LINGERING_POTION).toBuilder()
                .setData(ItemDataComponents.POTION_TYPE, PotionTypes.SWIFTNESS).build();
        ItemStack[][] grid = {{arrow, arrow, arrow}, {arrow, potion, arrow}, {arrow, arrow, arrow}};

        CloudRecipeRegistry.CraftingMatch match = CloudRecipeRegistry.get().matchCraftingGrid(grid, id -> null);

        assertNotNull(match);
        assertEquals(8, match.assembly().result().getCount());
        assertEquals(PotionTypes.SWIFTNESS, match.assembly().result().get(ItemDataComponents.POTION_TYPE));
        assertTrue(match.assembly().remainders().isEmpty());
    }

    @Test
    void extendingAMapRequiresEightPaperAndAnUnlockedMapBelowMaxScale() {
        ItemStack filled = ItemStack.from(ItemTypes.FILLED_MAP).toBuilder()
                .setData(ItemDataComponents.MAP_ID, 42L).build();
        ItemStack paper = ItemStack.from(ItemTypes.PAPER);
        ItemStack[][] grid = {{paper, paper, paper}, {paper, filled, paper}, {paper, paper, paper}};
        MapView map = InterfaceProxy.create(MapView.class, Map.of("getScale", MapScale.CLOSEST));

        CraftingAssembly match = SpecialCrafting.assemble(MAP_EXTENDING, grid, id -> id == 42 ? map : null);

        assertNotNull(match);
        assertSame(map, match.mapToExtend());
        assertNull(SpecialCrafting.assemble(MAP_EXTENDING, grid, id -> null));
        assertNull(SpecialCrafting.assemble(MAP_EXTENDING, grid, id -> InterfaceProxy.create(
                MapView.class, Map.of("getScale", MapScale.FARTHEST))));
        assertNull(SpecialCrafting.assemble(MAP_EXTENDING, grid, id -> InterfaceProxy.create(
                MapView.class, Map.of("getScale", MapScale.CLOSEST, "isLocked", true))));
        grid[2][2] = ItemStack.EMPTY;
        assertNull(SpecialCrafting.assemble(MAP_EXTENDING, grid, id -> map));
    }

    private static CraftingAssembly assemble(SpecialRecipeKind kind, ItemStack... items) {
        return SpecialCrafting.assemble(kind, new ItemStack[][]{items}, id -> null);
    }
}
