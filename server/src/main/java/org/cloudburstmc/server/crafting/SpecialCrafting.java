package org.cloudburstmc.server.crafting;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentType;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.item.*;
import org.cloudburstmc.api.item.data.WrittenBook;
import org.cloudburstmc.api.map.MapScale;
import org.cloudburstmc.api.map.MapView;
import org.cloudburstmc.api.util.data.BannerType;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.api.util.data.FireworkData;
import org.cloudburstmc.api.util.data.FireworkData.Explosion;
import org.cloudburstmc.api.util.data.FireworkData.Shape;
import org.cloudburstmc.server.item.BannerItems;
import org.cloudburstmc.server.item.VanillaItemDyes;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.*;
import java.util.function.LongFunction;

@UtilityClass
public class SpecialCrafting {

    private static final Map<ItemType, Shape> FIREWORK_SHAPES = Map.ofEntries(
            Map.entry(ItemTypes.FIRE_CHARGE, Shape.LARGE_BALL),
            Map.entry(ItemTypes.GOLD_NUGGET, Shape.STAR_SHAPED),
            Map.entry(ItemTypes.FEATHER, Shape.BURST),
            Map.entry(ItemTypes.CREEPER_HEAD, Shape.CREEPER_SHAPED),
            Map.entry(ItemTypes.DRAGON_HEAD, Shape.CREEPER_SHAPED),
            Map.entry(ItemTypes.PIGLIN_HEAD, Shape.CREEPER_SHAPED),
            Map.entry(ItemTypes.PLAYER_HEAD, Shape.CREEPER_SHAPED),
            Map.entry(ItemTypes.SKELETON_SKULL, Shape.CREEPER_SHAPED),
            Map.entry(ItemTypes.WITHER_SKELETON_SKULL, Shape.CREEPER_SHAPED),
            Map.entry(ItemTypes.ZOMBIE_HEAD, Shape.CREEPER_SHAPED)
    );

    public static @Nullable CraftingAssembly assemble(SpecialRecipeKind kind, ItemStack[][] grid, LongFunction<@Nullable MapView> findMap) {
        List<Ingredient> input = ingredients(grid);
        return switch (kind) {
            case FIREWORKS -> fireworks(input);
            case BANNER_DUPLICATION -> duplicateBanner(input);
            case SHIELD_DECORATION -> decorateShield(input);
            case BOOK_CLONING -> cloneBook(input);
            case MAP_EXTENDING -> extendMap(grid, findMap);
            case REPAIR -> repair(input);
        };
    }

    private static @Nullable CraftingAssembly fireworks(List<Ingredient> input) {
        int paper = 0;
        int powder = 0;
        boolean trail = false;
        boolean flicker = false;
        Shape shape = null;
        ItemStack star = ItemStack.EMPTY;
        List<Explosion> explosions = new ArrayList<>();
        List<DyeColor> colors = new ArrayList<>();
        List<Integer> tints = new ArrayList<>();

        for (Ingredient ingredient : input) {
            ItemStack item = ingredient.item();
            ItemType type = item.getType();
            DyeColor dye = DyeColor.fromDyeItem(type);
            if (type == ItemTypes.PAPER) {
                paper++;
            } else if (type == ItemTypes.GUNPOWDER) {
                powder++;
            } else if (type == ItemTypes.FIREWORK_STAR) {
                star = item;
                FireworkData data = item.get(ItemDataComponents.FIREWORK_DATA);
                if (data == null || data.explosions().isEmpty()) {
                    return null;
                }
                explosions.add(data.explosions().getFirst());
            } else if (dye != null) {
                colors.add(dye);
                tints.add(Objects.requireNonNull(VanillaItemDyes.color(type), "dye tint"));
            } else if (type == ItemTypes.DIAMOND && !trail) {
                trail = true;
            } else if (type == ItemTypes.GLOWSTONE_DUST && !flicker) {
                flicker = true;
            } else if (shape == null && FIREWORK_SHAPES.containsKey(type)) {
                shape = FIREWORK_SHAPES.get(type);
            } else {
                return null;
            }
        }

        boolean rocketIngredients = input.size() == paper + powder + explosions.size();
        if (paper == 1 && powder >= 1 && powder <= 3 && rocketIngredients) {
            List<Explosion> rocketExplosions = explosions.stream()
                    .map(starExplosion -> new Explosion(starExplosion.colors(), starExplosion.fades(),
                            starExplosion.flicker(), starExplosion.trail(), starExplosion.shape(), 0))
                    .toList();
            return firework(ItemStack.from(ItemTypes.FIREWORK_ROCKET, 3), rocketExplosions, (byte) powder);
        }

        if (paper != 0 || colors.isEmpty()) {
            return null;
        }

        if (powder == 1 && explosions.isEmpty()) {
            int customColor = mixColors(tints) | 0xff000000;
            Explosion explosion = new Explosion(colors, List.of(), flicker, trail, shape == null ? Shape.SMALL_BALL : shape, customColor);
            return firework(ItemStack.from(ItemTypes.FIREWORK_STAR), List.of(explosion), (byte) 0);
        }

        if (powder == 0 && explosions.size() == 1 && input.size() == colors.size() + 1) {
            Explosion old = explosions.getFirst();
            Explosion faded = new Explosion(old.colors(), colors, old.flicker(), old.trail(), old.shape(), old.customColor());
            return firework(star.withCount(1), List.of(faded), (byte) 0);
        }

        return null;
    }

    private static CraftingAssembly firework(ItemStack item, List<Explosion> explosions, byte flight) {
        ItemStack result = item.toBuilder()
                .setData(ItemDataComponents.FIREWORK_DATA, new FireworkData(explosions, flight))
                .build();
        return new CraftingAssembly(result);
    }

    private static int mixColors(List<Integer> colors) {
        int red = 0;
        int green = 0;
        int blue = 0;
        int brightness = 0;

        for (int color : colors) {
            int r = color >> 16 & 255;
            int g = color >> 8 & 255;
            int b = color & 255;
            red += r;
            green += g;
            blue += b;
            brightness += Math.max(r, Math.max(g, b));
        }

        red /= colors.size();
        green /= colors.size();
        blue /= colors.size();
        int maximum = Math.max(red, Math.max(green, blue));
        if (maximum == 0) {
            return 0;
        }

        float factor = (float) brightness / colors.size() / maximum;
        return Math.min(255, (int) (red * factor)) << 16
                | Math.min(255, (int) (green * factor)) << 8
                | Math.min(255, (int) (blue * factor));
    }

    private static @Nullable CraftingAssembly duplicateBanner(List<Ingredient> input) {
        if (input.size() != 2) {
            return null;
        }

        Ingredient original = null;
        ItemStack blank = null;
        for (Ingredient ingredient : input) {
            ItemStack item = ingredient.item();
            if (item.getType() != ItemTypes.BANNER) {
                return null;
            }

            int layers = item.getOrDefault(ItemDataComponents.BANNER_PATTERNS, List.of()).size();
            if (BannerItems.isPlain(item) && blank == null) {
                blank = item;
            } else if (layers > 0 && layers <= 6 && original == null) {
                original = ingredient;
            } else {
                return null;
            }
        }

        if (original == null || blank == null || color(original.item()) != color(blank)) {
            return null;
        }

        ItemStack copy = original.item().withCount(1);
        return new CraftingAssembly(copy, Map.of(original.slot(), copy));
    }

    private static @Nullable CraftingAssembly decorateShield(List<Ingredient> input) {
        if (input.size() != 2) {
            return null;
        }

        ItemStack shield = ItemStack.EMPTY;
        ItemStack banner = ItemStack.EMPTY;
        for (Ingredient ingredient : input) {
            ItemStack item = ingredient.item();
            if (item.getType() == ItemTypes.SHIELD && !item.has(ItemDataComponents.BASE_COLOR)) {
                shield = item;
            } else if (item.getType() == ItemTypes.BANNER) {
                banner = item;
            }
        }

        if (shield.isEmpty() || banner.isEmpty()) {
            return null;
        }

        ItemStackBuilder result = shield.withCount(1).toBuilder().setData(ItemDataComponents.BASE_COLOR, color(banner));
        BannerItems.setDesign(result,
                banner.getOrDefault(ItemDataComponents.BANNER_TYPE, BannerType.DEFAULT),
                banner.getOrDefault(ItemDataComponents.BANNER_PATTERNS, List.of())
        );

        return new CraftingAssembly(result.build());
    }

    private static DyeColor color(ItemStack banner) {
        return banner.getOrDefault(ItemDataComponents.COLOR, DyeColor.BLACK);
    }

    private static @Nullable CraftingAssembly cloneBook(List<Ingredient> input) {
        Ingredient original = null;
        int copies = 0;
        for (Ingredient ingredient : input) {
            ItemType type = ingredient.item().getType();
            if (type == ItemTypes.WRITABLE_BOOK) {
                copies++;
            } else if (type == ItemTypes.WRITTEN_BOOK && original == null) {
                original = ingredient;
            } else {
                return null;
            }
        }

        if (original == null || copies == 0) {
            return null;
        }

        WrittenBook book = original.item().get(ItemDataComponents.BOOK_DATA);
        if (book == null || book.getGeneration() < 0 || book.getGeneration() >= 2) {
            return null;
        }

        WrittenBook copy = WrittenBook.of(book.getGeneration() + 1, book.getTitle(), book.getAuthor(), book.getXuid(), book.getId(), book.isResolved(), book.getPages());
        ItemStack result = original.item().withCount(copies).toBuilder().setData(ItemDataComponents.BOOK_DATA, copy).build();
        return new CraftingAssembly(result, Map.of(original.slot(), original.item().withCount(1)));
    }

    private static @Nullable CraftingAssembly extendMap(ItemStack[][] grid, LongFunction<@Nullable MapView> findMap) {
        if (grid.length != 3 || grid[0].length != 3 || grid[1].length != 3 || grid[2].length != 3) {
            return null;
        }

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                ItemStack item = grid[y][x];
                ItemType expected = x == 1 && y == 1 ? ItemTypes.FILLED_MAP : ItemTypes.PAPER;
                if (item.isEmpty() || item.getType() != expected) {
                    return null;
                }
            }
        }

        ItemStack item = grid[1][1];
        Long id = item.get(ItemDataComponents.MAP_ID);
        MapView map = id == null ? null : findMap.apply(id);
        if (map == null || map.isLocked() || map.getScale() == MapScale.FARTHEST) {
            return null;
        }

        return new CraftingAssembly(item.withCount(1), Map.of(), map);
    }

    private static @Nullable CraftingAssembly repair(List<Ingredient> input) {
        if (input.size() != 2) {
            return null;
        }

        ItemStack first = input.get(0).item();
        ItemStack second = input.get(1).item();
        if (first.getType() != second.getType() || first.getCount() != 1 || second.getCount() != 1 || first.getDamage() <= 0 || second.getDamage() <= 0) {
            return null;
        }

        int maximum = CloudItemRegistry.get()
                .requireComponent(first.getType(), ItemBehaviors.GET_MAX_DAMAGE)
                .execute(first);
        if (maximum <= 0) {
            return null;
        }

        int remaining = Math.max(0, maximum - first.getDamage()) + Math.max(0, maximum - second.getDamage());
        int damage = Math.max(0, maximum - remaining - maximum / 20);
        ItemStack result = ItemStack.from(first.getType());
        ItemStackBuilder builder = (damage == 0 ? result : result.withDamage(damage)).toBuilder();
        Map<EnchantmentType, Enchantment> curses = new HashMap<>();
        for (Ingredient ingredient : input) {
            Map<EnchantmentType, Enchantment> enchantments = ingredient.item().getOrDefault(ItemDataComponents.ENCHANTMENTS, Map.of());
            for (Enchantment enchantment : enchantments.values()) {
                if (enchantment.type() == EnchantmentTypes.BINDING || enchantment.type() == EnchantmentTypes.VANISHING) {
                    curses.merge(enchantment.type(), enchantment, (a, b) -> a.level() >= b.level() ? a : b);
                }
            }
        }

        if (!curses.isEmpty()) {
            builder.setData(ItemDataComponents.ENCHANTMENTS, curses);
        }

        return new CraftingAssembly(builder.build());
    }

    private static List<Ingredient> ingredients(ItemStack[][] grid) {
        List<Ingredient> ingredients = new ArrayList<>();
        int slot = 0;
        for (ItemStack[] row : grid) {
            for (ItemStack item : row) {
                if (!item.isEmpty()) {
                    ingredients.add(new Ingredient(slot, item));
                }
                slot++;
            }
        }
        return ingredients;
    }

    private record Ingredient(int slot, ItemStack item) {
    }
}
