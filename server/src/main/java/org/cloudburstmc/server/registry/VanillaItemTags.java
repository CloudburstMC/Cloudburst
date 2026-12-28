package org.cloudburstmc.server.registry;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.item.ItemTag;
import org.cloudburstmc.api.item.ItemTagKey;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Identifier;

import java.util.*;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.cloudburstmc.api.item.ItemTags.*;
import static org.cloudburstmc.api.item.ItemTypes.*;

@UtilityClass
public class VanillaItemTags {

    private static final Map<ItemTagKey, Set<Identifier>> DIRECT = new IdentityHashMap<>();
    private static final Map<ItemTagKey, ItemTag> RESOLVED = new IdentityHashMap<>();

    static {
        tag(AXES, WOODEN_AXE, STONE_AXE, COPPER_AXE, IRON_AXE, GOLDEN_AXE, DIAMOND_AXE, NETHERITE_AXE);
        tag(BEACON_PAYMENT_ITEMS, IRON_INGOT, GOLD_INGOT, EMERALD, DIAMOND, NETHERITE_INGOT);
        tag(COPPER_GOLEM_STATUES, VanillaCopperBlocks.family(BlockTypes.COPPER_GOLEM_STATUE)
                .stream().map(block -> ItemTypes.get(block.getId()).orElseThrow()).toArray(ItemType[]::new));
        tag(LOGS_THAT_BURN, VanillaCookingData.charcoalInputs().toArray(ItemType[]::new));
        tag(MAP_INVISIBILITY_EQUIPMENT, CARVED_PUMPKIN, CREEPER_HEAD, DRAGON_HEAD, PIGLIN_HEAD,
                PLAYER_HEAD, SKELETON_SKULL, WITHER_SKELETON_SKULL, ZOMBIE_HEAD
        );
        tag(MUSHROOMS_FOR_STEW, BROWN_MUSHROOM, RED_MUSHROOM, SHELF_MUSHROOM);
        initWoodenToolMaterials();
        initStoneToolMaterials();
        initCopperToolMaterials();
        initIronToolMaterials();
        initGoldToolMaterials();
        initDiamondToolMaterials();
        initNetheriteToolMaterials();
        initArmorRepairMaterials();
        initDampensVibrations();
        tag(TRIMMABLE_ARMORS,
                LEATHER_HELMET, LEATHER_CHESTPLATE, LEATHER_LEGGINGS, LEATHER_BOOTS,
                CHAINMAIL_HELMET, CHAINMAIL_CHESTPLATE, CHAINMAIL_LEGGINGS, CHAINMAIL_BOOTS,
                COPPER_HELMET, COPPER_CHESTPLATE, COPPER_LEGGINGS, COPPER_BOOTS,
                IRON_HELMET, IRON_CHESTPLATE, IRON_LEGGINGS, IRON_BOOTS,
                GOLDEN_HELMET, GOLDEN_CHESTPLATE, GOLDEN_LEGGINGS, GOLDEN_BOOTS,
                DIAMOND_HELMET, DIAMOND_CHESTPLATE, DIAMOND_LEGGINGS, DIAMOND_BOOTS,
                NETHERITE_HELMET, NETHERITE_CHESTPLATE, NETHERITE_LEGGINGS, NETHERITE_BOOTS,
                TURTLE_HELMET
        );
    }

    public static void freeze() {
        for (ItemTagKey key : keys()) {
            RESOLVED.put(key, new ResolvedItemTag(key, ids(key)));
        }
    }

    public static ItemTag resolve(ItemTagKey key) {
        ItemTag tag = RESOLVED.get(key);
        if (tag == null) {
            throw new IllegalArgumentException("Unknown item tag: " + key);
        }

        return tag;
    }

    public static Collection<ItemTag> all() {
        return Set.copyOf(RESOLVED.values());
    }

    private static Set<ItemTagKey> keys() {
        Set<ItemTagKey> keys = Collections.newSetFromMap(new IdentityHashMap<>());
        keys.addAll(DIRECT.keySet());
        return keys;
    }

    private static void initDampensVibrations() {
        tag(DAMPENS_VIBRATIONS,
                BLACK_WOOL,
                BLUE_WOOL,
                BROWN_WOOL,
                CYAN_WOOL,
                GRAY_WOOL,
                GREEN_WOOL,
                LIGHT_BLUE_WOOL,
                LIGHT_GRAY_WOOL,
                LIME_WOOL,
                MAGENTA_WOOL,
                ORANGE_WOOL,
                PINK_WOOL,
                PURPLE_WOOL,
                RED_WOOL,
                WHITE_WOOL,
                YELLOW_WOOL
        );
        tag(DAMPENS_VIBRATIONS,
                BLACK_CARPET,
                BLUE_CARPET,
                BROWN_CARPET,
                CYAN_CARPET,
                GRAY_CARPET,
                GREEN_CARPET,
                LIGHT_BLUE_CARPET,
                LIGHT_GRAY_CARPET,
                LIME_CARPET,
                MAGENTA_CARPET,
                ORANGE_CARPET,
                PINK_CARPET,
                PURPLE_CARPET,
                RED_CARPET,
                WHITE_CARPET,
                YELLOW_CARPET
        );
        tag(DAMPENS_VIBRATIONS,
                BLACK_WOOL_SLAB,
                BLUE_WOOL_SLAB,
                BROWN_WOOL_SLAB,
                CYAN_WOOL_SLAB,
                GRAY_WOOL_SLAB,
                GREEN_WOOL_SLAB,
                LIGHT_BLUE_WOOL_SLAB,
                LIGHT_GRAY_WOOL_SLAB,
                LIME_WOOL_SLAB,
                MAGENTA_WOOL_SLAB,
                ORANGE_WOOL_SLAB,
                PINK_WOOL_SLAB,
                PURPLE_WOOL_SLAB,
                RED_WOOL_SLAB,
                WHITE_WOOL_SLAB,
                YELLOW_WOOL_SLAB
        );
        tag(DAMPENS_VIBRATIONS,
                BLACK_WOOL_STAIRS,
                BLUE_WOOL_STAIRS,
                BROWN_WOOL_STAIRS,
                CYAN_WOOL_STAIRS,
                GRAY_WOOL_STAIRS,
                GREEN_WOOL_STAIRS,
                LIGHT_BLUE_WOOL_STAIRS,
                LIGHT_GRAY_WOOL_STAIRS,
                LIME_WOOL_STAIRS,
                MAGENTA_WOOL_STAIRS,
                ORANGE_WOOL_STAIRS,
                PINK_WOOL_STAIRS,
                PURPLE_WOOL_STAIRS,
                RED_WOOL_STAIRS,
                WHITE_WOOL_STAIRS,
                YELLOW_WOOL_STAIRS
        );
    }

    private static void tag(ItemTagKey tag, ItemType... types) {
        Set<Identifier> values = DIRECT.computeIfAbsent(tag, ignored -> new HashSet<>());
        for (ItemType type : types) {
            values.add(type.getId());
        }
    }

    private static Set<Identifier> ids(ItemTagKey tag) {
        checkNotNull(tag, "tag");
        return Set.copyOf(DIRECT.getOrDefault(tag, Set.of()));
    }

    private static Set<Identifier> requireIds(ItemTagKey tag) {
        checkNotNull(tag, "tag");
        Set<Identifier> ids = DIRECT.get(tag);
        if (ids == null) {
            throw new IllegalArgumentException("Unknown item tag: " + tag);
        }

        return Set.copyOf(ids);
    }

    private static void initStoneToolMaterials() {
        tag(STONE_TOOL_MATERIALS,
                BLACKSTONE,
                COBBLED_DEEPSLATE,
                COBBLESTONE
        );
    }

    private static void initCopperToolMaterials() {
        tag(COPPER_TOOL_MATERIALS, COPPER_INGOT);
    }

    private static void initIronToolMaterials() {
        tag(IRON_TOOL_MATERIALS, IRON_INGOT);
    }

    private static void initGoldToolMaterials() {
        tag(GOLD_TOOL_MATERIALS, GOLD_INGOT);
    }

    private static void initDiamondToolMaterials() {
        tag(DIAMOND_TOOL_MATERIALS, DIAMOND);
    }

    private static void initNetheriteToolMaterials() {
        tag(NETHERITE_TOOL_MATERIALS, NETHERITE_INGOT);
    }

    private static void initWoodenToolMaterials() {
        tag(WOODEN_TOOL_MATERIALS,
                ACACIA_PLANKS,
                BAMBOO_PLANKS,
                BIRCH_PLANKS,
                CHERRY_PLANKS,
                CRIMSON_PLANKS,
                DARK_OAK_PLANKS,
                JUNGLE_PLANKS,
                MANGROVE_PLANKS,
                OAK_PLANKS,
                PALE_OAK_PLANKS,
                POPLAR_PLANKS,
                SPRUCE_PLANKS,
                WARPED_PLANKS
        );
    }

    private static void initArmorRepairMaterials() {
        tag(REPAIRS_LEATHER_ARMOR, LEATHER);
        tag(REPAIRS_COPPER_ARMOR, COPPER_INGOT);
        tag(REPAIRS_CHAIN_ARMOR, IRON_INGOT);
        tag(REPAIRS_IRON_ARMOR, IRON_INGOT);
        tag(REPAIRS_GOLD_ARMOR, GOLD_INGOT);
        tag(REPAIRS_DIAMOND_ARMOR, DIAMOND);
        tag(REPAIRS_NETHERITE_ARMOR, NETHERITE_INGOT);
        tag(REPAIRS_TURTLE_HELMET, TURTLE_SCUTE);
        tag(REPAIRS_WOLF_ARMOR, ARMADILLO_SCUTE);
    }

    private record ResolvedItemTag(ItemTagKey key, Set<Identifier> ids) implements ItemTag {
        @Override
        public ItemTagKey getKey() {
            return this.key;
        }

        @Override
        public boolean isTagged(ItemType type) {
            checkNotNull(type, "type");
            return this.ids.contains(type.getId());
        }

        @Override
        public Set<ItemType> getValues() {
            Set<ItemType> values = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Identifier id : this.ids) {
                ItemType type = CloudItemRegistry.get().get(id)
                        .orElseGet(() -> ItemTypes.get(id).orElseGet(() -> ItemType.of(id)));
                values.add(type);
            }

            return Set.copyOf(values);
        }
    }
}
