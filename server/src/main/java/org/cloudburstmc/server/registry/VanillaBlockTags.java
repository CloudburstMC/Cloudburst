package org.cloudburstmc.server.registry;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.server.block.CloudBlockType;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import static org.cloudburstmc.api.block.BlockTags.*;
import static org.cloudburstmc.api.block.BlockTypes.*;

@UtilityClass
class VanillaBlockTags {

    private static final Map<BlockTagKey, Set<BlockType>> DIRECT = new IdentityHashMap<>();
    private static final Map<BlockTagKey, Set<BlockTagKey>> INCLUDES = new IdentityHashMap<>();
    private static final Map<BlockTagKey, BlockTag> RESOLVED = new IdentityHashMap<>();

    static {
        tag(CONSUMABLE_DOES_NOT_TELEPORT_TO);
        tag(COPPER_GOLEM_STATUES, VanillaCopperBlocks.family(COPPER_GOLEM_STATUE).toArray(BlockType[]::new));
        inherit(MINEABLE_WITH_PICKAXE, COPPER_GOLEM_STATUES);
        tag(CUSHION_USES_COLLISION_SHAPE, CAULDRON, HOPPER, COMPOSTER);
        tag(LANTERNS, LANTERN, SOUL_LANTERN);
        tag(LANTERNS, VanillaCopperBlocks.family(COPPER_LANTERN).toArray(BlockType[]::new));
        inherit(MINEABLE_WITH_PICKAXE, LANTERNS);
        tag(BEACON_BASE_BLOCKS, IRON_BLOCK, GOLD_BLOCK, EMERALD_BLOCK, DIAMOND_BLOCK, NETHERITE_BLOCK);
        tag(CONVERTIBLE_TO_MUD, DIRT, COARSE_DIRT, DIRT_WITH_ROOTS);
        tag(DOES_NOT_BLOCK_HOPPERS, BEE_NEST, BEEHIVE);
        tag(CAMPFIRES, CAMPFIRE, SOUL_CAMPFIRE);
        initReplaceable();
        initSnowloggable();
        initSolid();
        initTransparent();
        initStairs();
        initSlab();
        initDoubleSlab();
        initBed();
        initDoor();
        initTrapdoor();
        initLiquid();
        initCrops();
        initWalls();
        initBars();
        initWallPostOverride();
        initSign();
        initStem();
        tag(BLOCKS_WIND_CHARGE_EXPLOSIONS, BARRIER, BEDROCK);
        initButton();
        initPressurePlate();
        initRail();
        initClimbing();
        initGround();
        initShulkerBox();
        initFence();
        initFenceGate();
        initWool();
        initVibrations();
        initLog();
        initPlanks();
        initSapling();
        initLeaves();
        initShearsMining();
        initMineableWithShovel();
        initMineableWithPickaxe();
        initMineableWithAxe();
        initMineableWithHoe();
        initSwordMining();
        initToolTierRequirements();
        initBlockFamilies();

        tag(FLOWERS, ALLIUM, AZURE_BLUET, BLUE_ORCHID, CACTUS_FLOWER, CHERRY_LEAVES, CHORUS_FLOWER, CLOSED_EYEBLOSSOM, CORNFLOWER,
                DANDELION, FLOWERING_AZALEA, AZALEA_LEAVES_FLOWERED, GOLDEN_DANDELION, LILAC,
                LILY_OF_THE_VALLEY, MANGROVE_PROPAGULE, OPEN_EYEBLOSSOM, ORANGE_TULIP, OXEYE_DAISY, PEONY, PINK_PETALS,
                PINK_TULIP, PITCHER_PLANT, POPPY, RED_TULIP, ROSE_BUSH, SPORE_BLOSSOM, SUNFLOWER, TORCHFLOWER,
                WHITE_TULIP, WILDFLOWERS, WITHER_ROSE);
        tag(BENEATH_TREE_PODZOL_REPLACEABLE, COARSE_DIRT, DIRT, DIRT_WITH_ROOTS, GRASS_BLOCK, MOSS_BLOCK,
                MUD, MUDDY_MANGROVE_ROOTS, MYCELIUM, PALE_MOSS_BLOCK, PODZOL);

        tag(LIGHTNING_RODS, LIGHTNING_ROD, EXPOSED_LIGHTNING_ROD, WEATHERED_LIGHTNING_ROD,
                OXIDIZED_LIGHTNING_ROD, WAXED_LIGHTNING_ROD, WAXED_EXPOSED_LIGHTNING_ROD,
                WAXED_WEATHERED_LIGHTNING_ROD, WAXED_OXIDIZED_LIGHTNING_ROD);

        tag(SUPPORTS_CHORUS_FLOWER, END_STONE);
        tag(SPELEOTHEMS, POINTED_DRIPSTONE, SULFUR_SPIKE, ICICLE);
        tag(MELTS_ICICLE_ABOVE, MAGMA);
        inherit(MINEABLE_WITH_PICKAXE, SPELEOTHEMS);
        tag(MINEABLE_WITH_PICKAXE, ICE_CRYSTAL);
        inherit(TRANSPARENT, SPELEOTHEMS);
        tag(TRANSPARENT, ICE_CRYSTAL);
        tag(CORAL_BLOCKS, TUBE_CORAL_BLOCK, BRAIN_CORAL_BLOCK, BUBBLE_CORAL_BLOCK, FIRE_CORAL_BLOCK, HORN_CORAL_BLOCK);
        tag(CONDUIT_EFFECT_BLOCK, PRISMARINE, PRISMARINE_BRICKS, DARK_PRISMARINE, SEA_LANTERN);
        tag(CANNOT_SUPPORT_SEAGRASS, MAGMA);
        tag(CANNOT_SUPPORT_KELP, MAGMA);
        tag(CANNOT_REPLACE_BELOW_TREE_TRUNK, COARSE_DIRT, DIRT, DIRT_WITH_ROOTS, MOSS_BLOCK,
                MUD, MUDDY_MANGROVE_ROOTS, PALE_MOSS_BLOCK, PODZOL);
        tag(CANNOT_SUPPORT_SNOW_LAYER, ICE, BARRIER);
        tag(SUPPORT_OVERRIDE_SNOW_LAYER, HONEY_BLOCK, SOUL_SAND, MUD);
        tag(WATER_SOURCE_PLANTS, KELP, SEAGRASS);
        tag(SUPPORTS_LILY_PAD, ICE, FROSTED_ICE);
        tag(BlockTags.SAND, BlockTypes.SAND, RED_SAND, SUSPICIOUS_SAND);
        tag(SUPPORTS_SUGAR_CANE, DIRT, COARSE_DIRT, DIRT_WITH_ROOTS, MUD, MUDDY_MANGROVE_ROOTS,
                MOSS_BLOCK, PALE_MOSS_BLOCK, GRASS_BLOCK, PODZOL, MYCELIUM, BlockTypes.SAND, RED_SAND, SUSPICIOUS_SAND);
        tag(SUPPORTS_SUGAR_CANE_ADJACENTLY, FROSTED_ICE);
        tag(ENABLES_BUBBLE_COLUMN_PUSH_UP, SOUL_SAND);
        tag(ENABLES_BUBBLE_COLUMN_DRAG_DOWN, MAGMA);
        tag(CORALS, TUBE_CORAL, BRAIN_CORAL, BUBBLE_CORAL, FIRE_CORAL, HORN_CORAL,
                TUBE_CORAL_FAN, BRAIN_CORAL_FAN, BUBBLE_CORAL_FAN, FIRE_CORAL_FAN, HORN_CORAL_FAN);
        tag(WALL_CORALS, TUBE_CORAL_WALL_FAN, BRAIN_CORAL_WALL_FAN, BUBBLE_CORAL_WALL_FAN,
                FIRE_CORAL_WALL_FAN, HORN_CORAL_WALL_FAN);
        tag(UNDERWATER_BONEMEALS, SEAGRASS);
        inherit(UNDERWATER_BONEMEALS, CORALS, WALL_CORALS);
        tag(SUPPORTS_CHORUS_PLANT, END_STONE);
        tag(SUPPORTS_VEGETATION, DIRT, COARSE_DIRT, DIRT_WITH_ROOTS, FARMLAND, GRASS_BLOCK, MOSS_BLOCK,
                MUD, MUDDY_MANGROVE_ROOTS, MYCELIUM, PALE_MOSS_BLOCK, PODZOL);
        tag(SUPPORTS_CROPS, FARMLAND);
        inherit(SUPPORTS_STEM_CROPS, SUPPORTS_CROPS);
        inherit(SUPPORTS_STEM_FRUIT, SUPPORTS_VEGETATION);
        tag(SUPPORTS_NETHER_WART, SOUL_SAND);
        tag(SUPPORTS_COCOA, JUNGLE_LOG, JUNGLE_WOOD, STRIPPED_JUNGLE_LOG, STRIPPED_JUNGLE_WOOD);
        tag(GROWS_CROPS, FARMLAND);
        tag(MAINTAINS_FARMLAND, WHEAT, CARROTS, POTATOES, BEETROOT, MELON_STEM, PUMPKIN_STEM,
                TORCHFLOWER_CROP, TORCHFLOWER, PITCHER_CROP, MOVING_BLOCK);
        inherit(MAINTAINS_FARMLAND, FENCE_GATE);
        inherit(SUPPORTS_AZALEA, SUPPORTS_VEGETATION);
        tag(SUPPORTS_AZALEA, CLAY);
        inherit(SUPPORTS_MANGROVE_PROPAGULE, SUPPORTS_VEGETATION);
        tag(SUPPORTS_MANGROVE_PROPAGULE, CLAY);
        tag(SUPPORTS_HANGING_MANGROVE_PROPAGULE, MANGROVE_LEAVES);
        tag(SUPPORTS_SMALL_DRIPLEAF, CLAY, MOSS_BLOCK);
        inherit(SUPPORTS_BIG_DRIPLEAF, SUPPORTS_SMALL_DRIPLEAF);
        tag(SUPPORTS_BIG_DRIPLEAF, DIRT, GRASS_BLOCK, PODZOL, COARSE_DIRT, MYCELIUM,
                DIRT_WITH_ROOTS, MUD, MUDDY_MANGROVE_ROOTS, FARMLAND);
        tag(MANGROVE_LOGS_CAN_GROW_THROUGH, MUD, MUDDY_MANGROVE_ROOTS, MANGROVE_ROOTS,
                MANGROVE_LEAVES, MANGROVE_LOG, MANGROVE_PROPAGULE, MOSS_CARPET, VINE);
        tag(MANGROVE_ROOTS_CAN_GROW_THROUGH, MUD, MUDDY_MANGROVE_ROOTS, MANGROVE_ROOTS,
                MOSS_CARPET, VINE, MANGROVE_PROPAGULE, SNOW_LAYER);
        inherit(REPLACEABLE_BY_TREES, LEAVES);
        tag(REPLACEABLE_BY_TREES, PALE_MOSS_CARPET, SHORT_GRASS, FERN, DEADBUSH, VINE, GLOW_LICHEN,
                SUNFLOWER, LILAC, ROSE_BUSH, PEONY, TALL_GRASS, LARGE_FERN, HANGING_ROOTS, PITCHER_PLANT,
                WATER, FLOWING_WATER, SEAGRASS, BUSH, FIREFLY_BUSH, WARPED_ROOTS, NETHER_SPROUTS,
                CRIMSON_ROOTS, LEAF_LITTER, SHORT_DRY_GRASS, TALL_DRY_GRASS, SHELF_MUSHROOM,
                DANDELION, POPPY, BLUE_ORCHID, ALLIUM, AZURE_BLUET, RED_TULIP, ORANGE_TULIP, WHITE_TULIP,
                PINK_TULIP, OXEYE_DAISY, CORNFLOWER, LILY_OF_THE_VALLEY, WITHER_ROSE, TORCHFLOWER,
                OPEN_EYEBLOSSOM, CLOSED_EYEBLOSSOM, GOLDEN_DANDELION);
        tag(POTTABLE_PLANTS, DANDELION, GOLDEN_DANDELION, POPPY, BLUE_ORCHID, ALLIUM, AZURE_BLUET,
                RED_TULIP, ORANGE_TULIP, WHITE_TULIP, PINK_TULIP, OXEYE_DAISY, CORNFLOWER, LILY_OF_THE_VALLEY,
                WITHER_ROSE, TORCHFLOWER, CLOSED_EYEBLOSSOM, OPEN_EYEBLOSSOM, AZALEA, FLOWERING_AZALEA,
                OAK_SAPLING, SPRUCE_SAPLING, BIRCH_SAPLING, JUNGLE_SAPLING, ACACIA_SAPLING, DARK_OAK_SAPLING,
                CHERRY_SAPLING, PALE_OAK_SAPLING, POPLAR_SAPLING, MANGROVE_PROPAGULE, DEADBUSH, FERN, CACTUS,
                BAMBOO, BROWN_MUSHROOM, RED_MUSHROOM, CRIMSON_FUNGUS, WARPED_FUNGUS, CRIMSON_ROOTS, WARPED_ROOTS);
        inherit(SUPPORTS_DRY_VEGETATION, SUPPORTS_VEGETATION);
        tag(SUPPORTS_DRY_VEGETATION, BlockTypes.SAND, RED_SAND, HARDENED_CLAY,
                BLACK_TERRACOTTA, BLUE_TERRACOTTA, BROWN_TERRACOTTA, CYAN_TERRACOTTA,
                GRAY_TERRACOTTA, GREEN_TERRACOTTA, LIGHT_BLUE_TERRACOTTA, LIGHT_GRAY_TERRACOTTA,
                LIME_TERRACOTTA, MAGENTA_TERRACOTTA, ORANGE_TERRACOTTA, PINK_TERRACOTTA,
                PURPLE_TERRACOTTA, RED_TERRACOTTA, WHITE_TERRACOTTA, YELLOW_TERRACOTTA
        );
        inherit(SUPPORTS_WITHER_ROSE, SUPPORTS_VEGETATION);
        tag(SUPPORTS_WITHER_ROSE, NETHERRACK, SOUL_SAND, SOUL_SOIL);
        tag(BlockTags.FIRE, BlockTypes.FIRE, SOUL_FIRE);

        inherit(UNSTABLE_BOTTOM_CENTER, FENCE_GATE);
        inherit(TRANSPARENT, BARS, BEDS, BUTTON, CROPS, DOOR, FENCE, FENCE_GATE, GLASS_PANES, LIQUID, PRESSURE_PLATE, BlockTags.RAIL, SIGN, SLAB, STAIRS, STEM, TRAPDOOR, WALLS);
    }

    static void bind(BlockType type) {
        Set<BlockTagKey> tags = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockTagKey key : keys()) {
            if (values(key).contains(type)) {
                tags.add(key);
            }
        }

        CloudBlockType.require(type).bindTags(tags);
    }

    static void bindCustom(BlockType type, Set<BlockTagKey> tags) {
        Set<BlockTagKey> bound = Collections.newSetFromMap(new IdentityHashMap<>());
        tags.forEach(tag -> includeWithParents(tag, bound));
        CloudBlockType.require(type).bindTags(bound);

        for (BlockTagKey key : bound) {
            Set<BlockType> values = Collections.newSetFromMap(new IdentityHashMap<>());
            BlockTag current = RESOLVED.get(key);
            if (current != null) {
                values.addAll(current.getValues());
            }

            values.add(type);
            RESOLVED.put(key, new ResolvedBlockTag(key, Collections.unmodifiableSet(values)));
        }
    }

    static void freeze() {
        for (BlockTagKey key : keys()) {
            RESOLVED.put(key, new ResolvedBlockTag(key, values(key)));
        }
    }

    static BlockTag resolve(BlockTagKey key) {
        BlockTag tag = RESOLVED.get(key);
        if (tag == null) {
            throw new IllegalArgumentException("Unknown block tag: " + key);
        }

        return tag;
    }

    static Set<BlockType> values(BlockTagKey tag) {
        Set<BlockType> values = Collections.newSetFromMap(new IdentityHashMap<>());
        collect(tag, Collections.newSetFromMap(new IdentityHashMap<>()), values);
        return Collections.unmodifiableSet(values);
    }

    private static void includeWithParents(BlockTagKey tag, Set<BlockTagKey> bound) {
        if (!bound.add(tag)) {
            return;
        }

        INCLUDES.forEach((target, sources) -> {
            if (sources.contains(tag)) {
                includeWithParents(target, bound);
            }
        });
    }

    private static void collect(BlockTagKey tag, Set<BlockTagKey> visited, Set<BlockType> values) {
        if (!visited.add(tag)) {
            return;
        }

        values.addAll(DIRECT.getOrDefault(tag, Set.of()));
        for (BlockTagKey included : INCLUDES.getOrDefault(tag, Set.of())) {
            collect(included, visited, values);
        }
    }

    private static Set<BlockTagKey> keys() {
        Set<BlockTagKey> keys = Collections.newSetFromMap(new IdentityHashMap<>());
        keys.addAll(DIRECT.keySet());
        keys.addAll(INCLUDES.keySet());
        return keys;
    }

    private static void tag(BlockTagKey tag, BlockType... types) {
        Collections.addAll(DIRECT.computeIfAbsent(tag,
                ignored -> Collections.newSetFromMap(new IdentityHashMap<>())), types);
    }

    private static void inherit(BlockTagKey target, BlockTagKey... sources) {
        Collections.addAll(INCLUDES.computeIfAbsent(target,
                ignored -> Collections.newSetFromMap(new IdentityHashMap<>())), sources);
    }

    private static void initReplaceable() {
        tag(REPLACEABLE,
                AIR, BUBBLE_COLUMN, CRIMSON_ROOTS, DEADBUSH, FERN, BlockTypes.FIRE, FLOWING_LAVA, FLOWING_WATER,
                GLOW_LICHEN, LARGE_FERN, LAVA, LEAF_LITTER, NETHER_SPROUTS, PINK_PETALS, RESIN_CLUMP,
                SCULK_VEIN, SEAGRASS, SHORT_GRASS, SNOW_LAYER, SOUL_FIRE, TALL_GRASS, VINE, WARPED_ROOTS,
                WATER, WILDFLOWERS,
                LIGHT_BLOCK_0, LIGHT_BLOCK_1, LIGHT_BLOCK_2, LIGHT_BLOCK_3,
                LIGHT_BLOCK_4, LIGHT_BLOCK_5, LIGHT_BLOCK_6, LIGHT_BLOCK_7,
                LIGHT_BLOCK_8, LIGHT_BLOCK_9, LIGHT_BLOCK_10, LIGHT_BLOCK_11,
                LIGHT_BLOCK_12, LIGHT_BLOCK_13, LIGHT_BLOCK_14, LIGHT_BLOCK_15);
    }

    private static void initSnowloggable() {
        tag(SNOWLOGGABLE,
                ALLIUM, AZURE_BLUET, BLUE_ORCHID, BROWN_MUSHROOM, BUSH, CACTUS_FLOWER,
                CLOSED_EYEBLOSSOM, CORNFLOWER, CRIMSON_FUNGUS, CRIMSON_ROOTS, DANDELION, FERN,
                FIREFLY_BUSH, GOLDEN_DANDELION, LILY_OF_THE_VALLEY, NETHER_SPROUTS, OPEN_EYEBLOSSOM,
                ORANGE_TULIP, OXEYE_DAISY, PINK_PETALS, PINK_TULIP, POPPY, RED_MUSHROOM, RED_SHRUB,
                RED_TULIP, SHORT_DRY_GRASS, SHORT_GRASS, TALL_DRY_GRASS, TORCHFLOWER, WARPED_FUNGUS,
                WARPED_ROOTS, WHITE_TULIP, WILDFLOWERS, WITHER_ROSE
        );
    }

    private static void initSolid() {
        tag(SOLID, BRITTLE_ICE, CALCITE_PILLAR, CALCITE_WALL, CHISELED_PACKED_ICE, CHISELED_SOULSHALE,
                PACKED_ICE_BRICKS, PACKED_ICE_BRICK_WALL, POLISHED_CALCITE, POLISHED_CALCITE_BRICKS,
                POLISHED_CALCITE_BRICK_WALL, POLISHED_CALCITE_WALL, SNOW_BRICKS, SNOW_BRICK_WALL);
        tag(SOLID,
                ACACIA_BUTTON,
                ACACIA_DOOR,
                ACACIA_FENCE,
                ACACIA_FENCE_GATE,
                ACACIA_LEAVES,
                ACACIA_LOG,
                ACACIA_PLANKS,
                ACACIA_PRESSURE_PLATE,
                ACACIA_SLAB,
                ACACIA_STAIRS,
                ACACIA_STANDING_SIGN,
                ACACIA_TRAPDOOR,
                ACACIA_WALL_SIGN,
                ACACIA_WOOD,
                ALLOW,
                ANCIENT_DEBRIS,
                ANVIL,
                AZALEA_LEAVES,
                AZALEA_LEAVES_FLOWERED,
                BAMBOO_BUTTON,
                BAMBOO_DOOR,
                BAMBOO_FENCE,
                BAMBOO_FENCE_GATE,
                BAMBOO_MOSAIC,
                BAMBOO_MOSAIC_SLAB,
                BAMBOO_MOSAIC_STAIRS,
                BAMBOO_PLANKS,
                BAMBOO_PRESSURE_PLATE,
                BAMBOO_SLAB,
                BAMBOO_STAIRS,
                BAMBOO_STANDING_SIGN,
                BAMBOO_TRAPDOOR,
                BAMBOO_WALL_SIGN,
                BARREL,
                BARRIER,
                BASALT,
                BEACON,
                BED,
                BEDROCK,
                BEEHIVE,
                BEE_NEST,
                BELL,
                BIRCH_BUTTON,
                BIRCH_DOOR,
                BIRCH_FENCE,
                BIRCH_FENCE_GATE,
                BIRCH_LEAVES,
                BIRCH_LOG,
                BIRCH_PLANKS,
                BIRCH_PRESSURE_PLATE,
                BIRCH_SLAB,
                BIRCH_STAIRS,
                BIRCH_STANDING_SIGN,
                BIRCH_TRAPDOOR,
                BIRCH_WALL_SIGN,
                BIRCH_WOOD,
                BLACKSTONE,
                BLACK_CONCRETE,
                BLACK_CONCRETE_POWDER,
                BLACK_GLAZED_TERRACOTTA,
                BLACK_SHULKER_BOX,
                BLACK_STAINED_GLASS,
                BLACK_STAINED_GLASS_PANE,
                BLACK_TERRACOTTA,
                BLACK_WOOL,
                BLAST_FURNACE,
                BLUE_CONCRETE,
                BLUE_CONCRETE_POWDER,
                BLUE_GLAZED_TERRACOTTA,
                BLUE_ICE,
                BLUE_SHULKER_BOX,
                BLUE_STAINED_GLASS,
                BLUE_STAINED_GLASS_PANE,
                BLUE_TERRACOTTA,
                BLUE_WOOL,
                BONE_BLOCK,
                BOOKSHELF,
                BORDER_BLOCK,
                BRAIN_CORAL_BLOCK,
                BREWING_STAND,
                BRICK_BLOCK,
                BRICK_SLAB,
                BRICK_STAIRS,
                BROWN_CONCRETE,
                BROWN_CONCRETE_POWDER,
                BROWN_GLAZED_TERRACOTTA,
                BROWN_MUSHROOM_BLOCK,
                BROWN_SHULKER_BOX,
                BROWN_STAINED_GLASS,
                BROWN_STAINED_GLASS_PANE,
                BROWN_TERRACOTTA,
                BROWN_WOOL,
                BUBBLE_CORAL_BLOCK,
                CACTUS,
                CAKE,
                CALCITE,
                CAMERA,
                CARTOGRAPHY_TABLE,
                CARVED_PUMPKIN,
                CAULDRON,
                CHAIN_COMMAND_BLOCK,
                CHEMICAL_HEAT,
                CHERRY_BUTTON,
                CHERRY_DOOR,
                CHERRY_FENCE,
                CHERRY_FENCE_GATE,
                CHERRY_LEAVES,
                CHERRY_LOG,
                CHERRY_PLANKS,
                CHERRY_PRESSURE_PLATE,
                CHERRY_SLAB,
                CHERRY_STAIRS,
                CHERRY_STANDING_SIGN,
                CHERRY_TRAPDOOR,
                CHERRY_WALL_SIGN,
                CHERRY_WOOD,
                CHEST,
                CHISELED_DEEPSLATE,
                CHISELED_STONE_BRICKS,
                CHORUS_FLOWER,
                CHORUS_PLANT,
                CLAY,
                COAL_BLOCK,
                COAL_ORE,
                COARSE_DIRT,
                COBBLED_DEEPSLATE,
                COBBLESTONE,
                COBBLESTONE_SLAB,
                COBBLESTONE_STAIRS,
                COBBLESTONE_WALL,
                COMMAND_BLOCK,
                COMPOSTER,
                COMPOUND_CREATOR,
                COPPER_BLOCK,
                COPPER_ORE,
                CRACKED_DEEPSLATE_BRICKS,
                CRACKED_DEEPSLATE_TILES,
                CRACKED_STONE_BRICKS,
                CRAFTING_TABLE,
                CRIMSON_BUTTON,
                CRIMSON_DOOR,
                CRIMSON_FENCE,
                CRIMSON_FENCE_GATE,
                CRIMSON_HYPHAE,
                CRIMSON_PLANKS,
                CRIMSON_PRESSURE_PLATE,
                CRIMSON_SLAB,
                CRIMSON_STAIRS,
                CRIMSON_STANDING_SIGN,
                CRIMSON_STEM,
                CRIMSON_TRAPDOOR,
                CRIMSON_WALL_SIGN,
                CRYING_OBSIDIAN,
                CUT_COPPER,
                CYAN_CONCRETE,
                CYAN_CONCRETE_POWDER,
                CYAN_GLAZED_TERRACOTTA,
                CYAN_SHULKER_BOX,
                CYAN_STAINED_GLASS,
                CYAN_STAINED_GLASS_PANE,
                CYAN_TERRACOTTA,
                CYAN_WOOL,
                DARKOAK_STANDING_SIGN,
                DARKOAK_WALL_SIGN,
                DARK_OAK_BUTTON,
                DARK_OAK_DOOR,
                DARK_OAK_FENCE,
                DARK_OAK_FENCE_GATE,
                DARK_OAK_LEAVES,
                DARK_OAK_LOG,
                DARK_OAK_PLANKS,
                DARK_OAK_PRESSURE_PLATE,
                DARK_OAK_SLAB,
                DARK_OAK_STAIRS,
                DARK_OAK_TRAPDOOR,
                DARK_OAK_WOOD,
                DAYLIGHT_DETECTOR,
                DAYLIGHT_DETECTOR_INVERTED,
                DEAD_BRAIN_CORAL_BLOCK,
                DEAD_BUBBLE_CORAL_BLOCK,
                DEAD_FIRE_CORAL_BLOCK,
                DEAD_HORN_CORAL_BLOCK,
                DEAD_TUBE_CORAL_BLOCK,
                DEEPSLATE_BRICKS,
                DEEPSLATE_COAL_ORE,
                DEEPSLATE_COPPER_ORE,
                DEEPSLATE_DIAMOND_ORE,
                DEEPSLATE_EMERALD_ORE,
                DEEPSLATE_GOLD_ORE,
                DEEPSLATE_IRON_ORE,
                DEEPSLATE_LAPIS_ORE,
                DEEPSLATE_REDSTONE_ORE,
                DEEPSLATE_TILES,
                DENY,
                DIAMOND_BLOCK,
                DIAMOND_ORE,
                DIRT,
                DIRT_WITH_ROOTS,
                DISPENSER,
                DRAGON_EGG,
                DRIED_KELP_BLOCK,
                DRIPSTONE_BLOCK,
                DROPPER,
                ELEMENT_0,
                EMERALD_BLOCK,
                EMERALD_ORE,
                ENCHANTING_TABLE,
                ENDER_CHEST,
                END_BRICKS,
                END_PORTAL_FRAME,
                END_STONE,
                FARMLAND,
                FIRE_CORAL_BLOCK,
                FLETCHING_TABLE,
                FROSTED_ICE,
                FURNACE,
                GILDED_BLACKSTONE,
                GLASS,
                GLASS_PANE,
                GLOWSTONE,
                GOLD_BLOCK,
                GOLD_ORE,
                GRASS_BLOCK,
                GRASS_PATH,
                GRAVEL,
                GRAY_CONCRETE,
                GRAY_CONCRETE_POWDER,
                GRAY_GLAZED_TERRACOTTA,
                GRAY_SHULKER_BOX,
                GRAY_STAINED_GLASS,
                GRAY_STAINED_GLASS_PANE,
                GRAY_TERRACOTTA,
                GRAY_WOOL,
                GREEN_CONCRETE,
                GREEN_CONCRETE_POWDER,
                GREEN_GLAZED_TERRACOTTA,
                GREEN_SHULKER_BOX,
                GREEN_STAINED_GLASS,
                GREEN_STAINED_GLASS_PANE,
                GREEN_TERRACOTTA,
                GREEN_WOOL,
                GRINDSTONE,
                HARDENED_CLAY,
                HARD_BLACK_STAINED_GLASS,
                HARD_BLACK_STAINED_GLASS_PANE,
                HARD_BLUE_STAINED_GLASS,
                HARD_BLUE_STAINED_GLASS_PANE,
                HARD_BROWN_STAINED_GLASS,
                HARD_BROWN_STAINED_GLASS_PANE,
                HARD_CYAN_STAINED_GLASS,
                HARD_CYAN_STAINED_GLASS_PANE,
                HARD_GLASS,
                HARD_GLASS_PANE,
                HARD_GRAY_STAINED_GLASS,
                HARD_GRAY_STAINED_GLASS_PANE,
                HARD_GREEN_STAINED_GLASS,
                HARD_GREEN_STAINED_GLASS_PANE,
                HARD_LIGHT_BLUE_STAINED_GLASS,
                HARD_LIGHT_BLUE_STAINED_GLASS_PANE,
                HARD_LIGHT_GRAY_STAINED_GLASS,
                HARD_LIGHT_GRAY_STAINED_GLASS_PANE,
                HARD_LIME_STAINED_GLASS,
                HARD_LIME_STAINED_GLASS_PANE,
                HARD_MAGENTA_STAINED_GLASS,
                HARD_MAGENTA_STAINED_GLASS_PANE,
                HARD_ORANGE_STAINED_GLASS,
                HARD_ORANGE_STAINED_GLASS_PANE,
                HARD_PINK_STAINED_GLASS,
                HARD_PINK_STAINED_GLASS_PANE,
                HARD_PURPLE_STAINED_GLASS,
                HARD_PURPLE_STAINED_GLASS_PANE,
                HARD_RED_STAINED_GLASS,
                HARD_RED_STAINED_GLASS_PANE,
                HARD_WHITE_STAINED_GLASS,
                HARD_WHITE_STAINED_GLASS_PANE,
                HARD_YELLOW_STAINED_GLASS,
                HARD_YELLOW_STAINED_GLASS_PANE,
                HAY_BLOCK,
                HEAVY_WEIGHTED_PRESSURE_PLATE,
                HONEYCOMB_BLOCK,
                HONEY_BLOCK,
                HOPPER,
                HORN_CORAL_BLOCK,
                ICE,
                INFESTED_CHISELED_STONE_BRICKS,
                INFESTED_COBBLESTONE,
                INFESTED_CRACKED_STONE_BRICKS,
                INFESTED_MOSSY_STONE_BRICKS,
                INFESTED_STONE,
                INFESTED_STONE_BRICKS,
                INFO_UPDATE,
                INFO_UPDATE2,
                INVISIBLE_BEDROCK,
                IRON_BARS,
                IRON_BLOCK,
                IRON_CHAIN,
                IRON_DOOR,
                IRON_ORE,
                IRON_TRAPDOOR,
                JIGSAW,
                JUKEBOX,
                JUNGLE_BUTTON,
                JUNGLE_DOOR,
                JUNGLE_FENCE,
                JUNGLE_FENCE_GATE,
                JUNGLE_LEAVES,
                JUNGLE_LOG,
                JUNGLE_PLANKS,
                JUNGLE_PRESSURE_PLATE,
                JUNGLE_SLAB,
                JUNGLE_STAIRS,
                JUNGLE_STANDING_SIGN,
                JUNGLE_TRAPDOOR,
                JUNGLE_WALL_SIGN,
                JUNGLE_WOOD,
                LANTERN,
                LAPIS_BLOCK,
                LAPIS_ORE,
                LECTERN,
                LIGHT_BLUE_CONCRETE,
                LIGHT_BLUE_CONCRETE_POWDER,
                LIGHT_BLUE_GLAZED_TERRACOTTA,
                LIGHT_BLUE_SHULKER_BOX,
                LIGHT_BLUE_STAINED_GLASS,
                LIGHT_BLUE_STAINED_GLASS_PANE,
                LIGHT_BLUE_TERRACOTTA,
                LIGHT_BLUE_WOOL,
                LIGHT_GRAY_CONCRETE,
                LIGHT_GRAY_CONCRETE_POWDER,
                LIGHT_GRAY_GLAZED_TERRACOTTA,
                LIGHT_GRAY_SHULKER_BOX,
                LIGHT_GRAY_STAINED_GLASS,
                LIGHT_GRAY_STAINED_GLASS_PANE,
                LIGHT_GRAY_TERRACOTTA,
                LIGHT_GRAY_WOOL,
                LIGHT_WEIGHTED_PRESSURE_PLATE,
                LIME_CONCRETE,
                LIME_CONCRETE_POWDER,
                LIME_GLAZED_TERRACOTTA,
                LIME_SHULKER_BOX,
                LIME_STAINED_GLASS,
                LIME_STAINED_GLASS_PANE,
                LIME_TERRACOTTA,
                LIME_WOOL,
                LODESTONE,
                LOOM,
                MAGENTA_CONCRETE,
                MAGENTA_CONCRETE_POWDER,
                MAGENTA_GLAZED_TERRACOTTA,
                MAGENTA_SHULKER_BOX,
                MAGENTA_STAINED_GLASS,
                MAGENTA_STAINED_GLASS_PANE,
                MAGENTA_TERRACOTTA,
                MAGENTA_WOOL,
                MAGMA,
                MANGROVE_BUTTON,
                MANGROVE_DOOR,
                MANGROVE_FENCE,
                MANGROVE_FENCE_GATE,
                MANGROVE_LEAVES,
                MANGROVE_LOG,
                MANGROVE_PLANKS,
                MANGROVE_PRESSURE_PLATE,
                MANGROVE_SLAB,
                MANGROVE_STAIRS,
                MANGROVE_STANDING_SIGN,
                MANGROVE_TRAPDOOR,
                MANGROVE_WALL_SIGN,
                MANGROVE_WOOD,
                MELON_BLOCK,
                MOB_SPAWNER,
                MOSSY_COBBLESTONE,
                MOSSY_STONE_BRICKS,
                MOSS_BLOCK,
                MOVING_BLOCK,
                MYCELIUM,
                NETHERITE_BLOCK,
                NETHERRACK,
                NETHER_BRICK,
                NETHER_BRICK_FENCE,
                NETHER_GOLD_ORE,
                NETHER_WART_BLOCK,
                NOTE_BLOCK,
                OAK_BUTTON,
                OAK_DOOR,
                OAK_FENCE,
                OAK_FENCE_GATE,
                OAK_LEAVES,
                OAK_LOG,
                OAK_PLANKS,
                OAK_PRESSURE_PLATE,
                OAK_SLAB,
                OAK_STAIRS,
                OAK_STANDING_SIGN,
                OAK_TRAPDOOR,
                OAK_WALL_SIGN,
                OAK_WOOD,
                OBSERVER,
                OBSIDIAN,
                ORANGE_CONCRETE,
                ORANGE_CONCRETE_POWDER,
                ORANGE_GLAZED_TERRACOTTA,
                ORANGE_SHULKER_BOX,
                ORANGE_STAINED_GLASS,
                ORANGE_STAINED_GLASS_PANE,
                ORANGE_TERRACOTTA,
                ORANGE_WOOL,
                PACKED_ICE,
                PINK_CONCRETE,
                PINK_CONCRETE_POWDER,
                PINK_GLAZED_TERRACOTTA,
                PINK_SHULKER_BOX,
                PINK_STAINED_GLASS,
                PINK_STAINED_GLASS_PANE,
                PINK_TERRACOTTA,
                PINK_WOOL,
                PISTON,
                PISTON_ARM_COLLISION,
                PODZOL,
                POLISHED_BLACKSTONE,
                POLISHED_BLACKSTONE_BRICKS,
                POLISHED_BLACKSTONE_BUTTON,
                POLISHED_BLACKSTONE_PRESSURE_PLATE,
                POLISHED_DEEPSLATE,
                PRISMARINE,
                PUMPKIN,
                PURPLE_CONCRETE,
                PURPLE_CONCRETE_POWDER,
                PURPLE_GLAZED_TERRACOTTA,
                PURPLE_SHULKER_BOX,
                PURPLE_STAINED_GLASS,
                PURPLE_STAINED_GLASS_PANE,
                PURPLE_TERRACOTTA,
                PURPLE_WOOL,
                PURPUR_BLOCK,
                QUARTZ_BLOCK,
                QUARTZ_ORE,
                REDSTONE_BLOCK,
                REDSTONE_LAMP,
                REDSTONE_ORE,
                RED_CONCRETE,
                RED_CONCRETE_POWDER,
                RED_GLAZED_TERRACOTTA,
                RED_MUSHROOM_BLOCK,
                RED_SAND,
                RED_SANDSTONE,
                RED_SHULKER_BOX,
                RED_STAINED_GLASS,
                RED_STAINED_GLASS_PANE,
                RED_TERRACOTTA,
                RED_WOOL,
                REPEATING_COMMAND_BLOCK,
                RESERVED6,
                RESPAWN_ANCHOR,
                BlockTypes.SAND,
                SANDSTONE,
                SEA_LANTERN,
                SHROOMLIGHT,
                SLIME,
                SMITHING_TABLE,
                SMOKER,
                SMOOTH_BASALT,
                SNOW,
                SOUL_SAND,
                SOUL_SOIL,
                SPONGE,
                SPORE_BLOSSOM,
                SPRUCE_BUTTON,
                SPRUCE_DOOR,
                SPRUCE_FENCE,
                SPRUCE_FENCE_GATE,
                SPRUCE_LEAVES,
                SPRUCE_LOG,
                SPRUCE_PLANKS,
                SPRUCE_PRESSURE_PLATE,
                SPRUCE_SLAB,
                SPRUCE_STAIRS,
                SPRUCE_STANDING_SIGN,
                SPRUCE_TRAPDOOR,
                SPRUCE_WALL_SIGN,
                SPRUCE_WOOD,
                STANDING_BANNER,
                STICKY_PISTON,
                STONE,
                STONECUTTER,
                STONECUTTER_BLOCK,
                STONE_BRICKS,
                STONE_BRICK_SLAB,
                STONE_BRICK_STAIRS,
                STONE_BUTTON,
                STONE_PRESSURE_PLATE,
                STONE_SLAB,
                STONE_STAIRS,
                STRUCTURE_BLOCK,
                TARGET,
                TNT,
                TRAPPED_CHEST,
                TUBE_CORAL_BLOCK,
                TUFF,
                TURTLE_EGG,
                UNDYED_SHULKER_BOX,
                WALL_BANNER,
                WARPED_BUTTON,
                WARPED_DOOR,
                WARPED_FENCE,
                WARPED_FENCE_GATE,
                WARPED_HYPHAE,
                WARPED_PLANKS,
                WARPED_PRESSURE_PLATE,
                WARPED_SLAB,
                WARPED_STAIRS,
                WARPED_STANDING_SIGN,
                WARPED_STEM,
                WARPED_TRAPDOOR,
                WARPED_WALL_SIGN,
                WET_SPONGE,
                WHITE_CONCRETE,
                WHITE_CONCRETE_POWDER,
                WHITE_GLAZED_TERRACOTTA,
                WHITE_SHULKER_BOX,
                WHITE_STAINED_GLASS,
                WHITE_STAINED_GLASS_PANE,
                WHITE_TERRACOTTA,
                WHITE_WOOL,
                YELLOW_CONCRETE,
                YELLOW_CONCRETE_POWDER,
                YELLOW_GLAZED_TERRACOTTA,
                YELLOW_SHULKER_BOX,
                YELLOW_STAINED_GLASS,
                YELLOW_STAINED_GLASS_PANE,
                YELLOW_TERRACOTTA,
                YELLOW_WOOL
        );
    }

    private static void initTransparent() {
        tag(TRANSPARENT,
                ACACIA_LEAVES,
                ACACIA_SAPLING,
                AIR,
                ALLIUM,
                AMETHYST_CLUSTER,
                ANVIL,
                AZALEA,
                AZALEA_LEAVES,
                AZALEA_LEAVES_FLOWERED,
                AZURE_BLUET,
                BAMBOO,
                BAMBOO_SAPLING,
                BARRIER,
                BEACON,
                BELL,
                BIG_DRIPLEAF,
                BIRCH_LEAVES,
                BIRCH_SAPLING,
                BLACK_CARPET,
                BLUE_CARPET,
                BLUE_ORCHID,
                BRAIN_CORAL,
                BRAIN_CORAL_FAN,
                BRAIN_CORAL_WALL_FAN,
                BREWING_STAND,
                BROWN_CARPET,
                BROWN_MUSHROOM,
                BUBBLE_COLUMN,
                BUBBLE_CORAL,
                BUBBLE_CORAL_FAN,
                BUBBLE_CORAL_WALL_FAN,
                CACTUS,
                CAKE,
                CALIBRATED_SCULK_SENSOR,
                CAMPFIRE,
                CAULDRON,
                CAVE_VINES,
                CAVE_VINES_BODY_WITH_BERRIES,
                CAVE_VINES_HEAD_WITH_BERRIES,
                CHERRY_LEAVES,
                CHERRY_SAPLING,
                CHEST,
                CHORUS_FLOWER,
                COCOA,
                CONDUIT,
                CORNFLOWER,
                CREEPER_HEAD,
                CRIMSON_FUNGUS,
                CRIMSON_ROOTS,
                CUT_COPPER_SLAB,
                CUT_COPPER_STAIRS,
                CYAN_CARPET,
                DANDELION,
                DARK_OAK_LEAVES,
                DARK_OAK_SAPLING,
                DAYLIGHT_DETECTOR,
                DAYLIGHT_DETECTOR_INVERTED,
                DEADBUSH,
                DEAD_BRAIN_CORAL,
                DEAD_BRAIN_CORAL_FAN,
                DEAD_BUBBLE_CORAL,
                DEAD_BUBBLE_CORAL_FAN,
                DEAD_FIRE_CORAL,
                DEAD_FIRE_CORAL_FAN,
                DEAD_HORN_CORAL,
                DEAD_HORN_CORAL_FAN,
                DEAD_TUBE_CORAL,
                DEAD_TUBE_CORAL_FAN,
                DRAGON_EGG,
                DRAGON_HEAD,
                ENCHANTING_TABLE,
                ENDER_CHEST,
                END_GATEWAY,
                END_PORTAL,
                END_PORTAL_FRAME,
                END_ROD,
                EXPOSED_CUT_COPPER_SLAB,
                EXPOSED_CUT_COPPER_STAIRS,
                FARMLAND,
                FERN,
                BlockTypes.FIRE,
                FIRE_CORAL,
                FIRE_CORAL_FAN,
                FIRE_CORAL_WALL_FAN,
                FLOWERING_AZALEA,
                FLOWER_POT,
                FROSTED_ICE,
                GLASS_PANE,
                GLOWSTONE,
                GLOW_LICHEN,
                GRAY_CARPET,
                GREEN_CARPET,
                GRINDSTONE,
                HANGING_ROOTS,
                HONEY_BLOCK,
                HOPPER,
                HORN_CORAL,
                HORN_CORAL_FAN,
                HORN_CORAL_WALL_FAN,
                ICE,
                INVISIBLE_BEDROCK,
                IRON_BARS,
                IRON_CHAIN,
                JUNGLE_LEAVES,
                JUNGLE_SAPLING,
                LADDER,
                LANTERN,
                LARGE_AMETHYST_BUD,
                LARGE_FERN,
                LECTERN,
                LEVER,
                LIGHTNING_ROD,
                LIGHT_BLOCK_0,
                LIGHT_BLOCK_1,
                LIGHT_BLOCK_2,
                LIGHT_BLOCK_3,
                LIGHT_BLOCK_4,
                LIGHT_BLOCK_5,
                LIGHT_BLOCK_6,
                LIGHT_BLOCK_7,
                LIGHT_BLOCK_8,
                LIGHT_BLOCK_9,
                LIGHT_BLOCK_10,
                LIGHT_BLOCK_11,
                LIGHT_BLOCK_12,
                LIGHT_BLOCK_13,
                LIGHT_BLOCK_14,
                LIGHT_BLOCK_15,
                LIGHT_BLUE_CARPET,
                LIGHT_GRAY_CARPET,
                LILAC,
                LILY_OF_THE_VALLEY,
                LIME_CARPET,
                LIT_PUMPKIN,
                MAGENTA_CARPET,
                MANGROVE_LEAVES,
                MEDIUM_AMETHYST_BUD,
                MOSS_CARPET,
                MOVING_BLOCK,
                NETHER_SPROUTS,
                NETHER_WART,
                OAK_LEAVES,
                OAK_SAPLING,
                OBSERVER,
                ORANGE_POPLAR_LEAVES,
                PALE_OAK_LEAVES,
                PALE_OAK_SAPLING,
                POPLAR_SAPLING,
                ORANGE_CARPET,
                ORANGE_TULIP,
                OXEYE_DAISY,
                OXIDIZED_CUT_COPPER_SLAB,
                OXIDIZED_CUT_COPPER_STAIRS,
                PEONY,
                PIGLIN_HEAD,
                PINK_CARPET,
                PINK_TULIP,
                PISTON_ARM_COLLISION,
                PLAYER_HEAD,
                POINTED_DRIPSTONE,
                POPPY,
                PORTAL,
                POWDER_SNOW,
                POWERED_COMPARATOR,
                POWERED_REPEATER,
                PURPLE_CARPET,
                REDSTONE_LAMP,
                REDSTONE_TORCH,
                REDSTONE_WIRE,
                RED_CARPET,
                RED_MUSHROOM,
                RED_POPLAR_LEAVES,
                RED_TULIP,
                REEDS,
                ROSE_BUSH,
                SCAFFOLDING,
                SCULK_SENSOR,
                SEAGRASS,
                SEA_LANTERN,
                SEA_PICKLE,
                SHORT_GRASS,
                SKELETON_SKULL,
                SMALL_AMETHYST_BUD,
                SMALL_DRIPLEAF_BLOCK,
                SNOW,
                SNOW_LAYER,
                SOUL_CAMPFIRE,
                SOUL_FIRE,
                SOUL_LANTERN,
                SOUL_TORCH,
                SPRUCE_LEAVES,
                SPRUCE_SAPLING,
                STANDING_BANNER,
                STONECUTTER,
                SUNFLOWER,
                SWEET_BERRY_BUSH,
                TALL_GRASS,
                TNT,
                TORCH,
                TRAPPED_CHEST,
                TRIPWIRE_HOOK,
                TRIP_WIRE,
                TUBE_CORAL,
                TUBE_CORAL_FAN,
                TUBE_CORAL_WALL_FAN,
                TURTLE_EGG,
                TWISTING_VINES,
                UNDYED_SHULKER_BOX,
                UNPOWERED_COMPARATOR,
                UNPOWERED_REPEATER,
                VINE,
                WALL_BANNER,
                WARPED_FUNGUS,
                WARPED_ROOTS,
                WATERLILY,
                WAXED_CUT_COPPER_SLAB,
                WAXED_CUT_COPPER_STAIRS,
                WAXED_EXPOSED_CUT_COPPER_SLAB,
                WAXED_EXPOSED_CUT_COPPER_STAIRS,
                WAXED_OXIDIZED_CUT_COPPER_SLAB,
                WAXED_OXIDIZED_CUT_COPPER_STAIRS,
                WAXED_WEATHERED_CUT_COPPER_SLAB,
                WAXED_WEATHERED_CUT_COPPER_STAIRS,
                WEATHERED_CUT_COPPER_SLAB,
                WEATHERED_CUT_COPPER_STAIRS,
                WEB,
                WEEPING_VINES,
                WHITE_CARPET,
                WHITE_TULIP,
                WITHER_ROSE,
                WITHER_SKELETON_SKULL,
                YELLOW_CARPET,
                YELLOW_POPLAR_LEAVES,
                ZOMBIE_HEAD
        );
    }

    private static void initStairs() {
        tag(STAIRS, BlockTypes.values().stream()
                .filter(type -> type.getTraits().contains(BlockTraits.STAIR_SHAPE))
                .toArray(BlockType[]::new));
    }

    private static void initBlockFamilies() {
        for (VanillaSlabAndStairFamily family : VanillaBlockFamilies.BUILDING_BLOCKS) {
            tag(SLAB, family.slab());
            tag(DOUBLE_SLAB, family.doubleSlab());
            tag(SOLID, family.slab(), family.doubleSlab(), family.stairs());

            if (values(MINEABLE_WITH_PICKAXE).contains(family.base())) {
                tag(MINEABLE_WITH_PICKAXE, family.slab(), family.doubleSlab(), family.stairs());
            }

            if (values(MINEABLE_WITH_SHOVEL).contains(family.base())) {
                tag(MINEABLE_WITH_SHOVEL, family.slab(), family.doubleSlab(), family.stairs());
            }

            if (values(WOOL).contains(family.base())) {
                tag(WOOL, family.slab(), family.doubleSlab(), family.stairs());
            }
        }
    }

    private static void initSlab() {
        tag(SLAB,
                ACACIA_SLAB,
                ANDESITE_SLAB,
                BAMBOO_MOSAIC_SLAB,
                BAMBOO_SLAB,
                BIRCH_SLAB,
                BLACKSTONE_SLAB,
                BRICK_SLAB,
                CHERRY_SLAB,
                CINNABAR_BRICK_SLAB,
                CINNABAR_SLAB,
                COBBLED_DEEPSLATE_SLAB,
                COBBLESTONE_SLAB,
                CRIMSON_SLAB,
                CUT_COPPER_SLAB,
                CUT_RED_SANDSTONE_SLAB,
                CUT_SANDSTONE_SLAB,
                DARK_OAK_SLAB,
                DARK_PRISMARINE_SLAB,
                DEEPSLATE_BRICK_SLAB,
                DEEPSLATE_TILE_SLAB,
                DIORITE_SLAB,
                END_STONE_BRICK_SLAB,
                EXPOSED_CUT_COPPER_SLAB,
                GRANITE_SLAB,
                JUNGLE_SLAB,
                MANGROVE_SLAB,
                MOSSY_COBBLESTONE_SLAB,
                MOSSY_STONE_BRICK_SLAB,
                MUD_BRICK_SLAB,
                NETHER_BRICK_SLAB,
                OAK_SLAB,
                OXIDIZED_CUT_COPPER_SLAB,
                PALE_OAK_SLAB,
                POPLAR_SLAB,
                PETRIFIED_OAK_SLAB,
                POLISHED_ANDESITE_SLAB,
                POLISHED_BLACKSTONE_BRICK_SLAB,
                POLISHED_BLACKSTONE_SLAB,
                POLISHED_CINNABAR_SLAB,
                POLISHED_DEEPSLATE_SLAB,
                POLISHED_DIORITE_SLAB,
                POLISHED_GRANITE_SLAB,
                POLISHED_SULFUR_SLAB,
                POLISHED_TUFF_SLAB,
                PRISMARINE_BRICK_SLAB,
                PRISMARINE_SLAB,
                PURPUR_SLAB,
                QUARTZ_SLAB,
                RED_NETHER_BRICK_SLAB,
                RED_SANDSTONE_SLAB,
                RESIN_BRICK_SLAB,
                SANDSTONE_SLAB,
                SMOOTH_QUARTZ_SLAB,
                SMOOTH_RED_SANDSTONE_SLAB,
                SMOOTH_SANDSTONE_SLAB,
                SMOOTH_STONE_SLAB,
                SPRUCE_SLAB,
                STONE_BRICK_SLAB,
                STONE_SLAB,
                SULFUR_BRICK_SLAB,
                SULFUR_SLAB,
                TUFF_BRICK_SLAB,
                TUFF_SLAB,
                WARPED_SLAB,
                WAXED_CUT_COPPER_SLAB,
                WAXED_EXPOSED_CUT_COPPER_SLAB,
                WAXED_OXIDIZED_CUT_COPPER_SLAB,
                WAXED_WEATHERED_CUT_COPPER_SLAB,
                WEATHERED_CUT_COPPER_SLAB
        );
    }

    private static void initDoubleSlab() {
        tag(DOUBLE_SLAB,
                ACACIA_DOUBLE_SLAB,
                ANDESITE_DOUBLE_SLAB,
                BAMBOO_DOUBLE_SLAB,
                BAMBOO_MOSAIC_DOUBLE_SLAB,
                BIRCH_DOUBLE_SLAB,
                BLACKSTONE_DOUBLE_SLAB,
                BRICK_DOUBLE_SLAB,
                CHERRY_DOUBLE_SLAB,
                CINNABAR_BRICK_DOUBLE_SLAB,
                CINNABAR_DOUBLE_SLAB,
                COBBLED_DEEPSLATE_DOUBLE_SLAB,
                COBBLESTONE_DOUBLE_SLAB,
                CRIMSON_DOUBLE_SLAB,
                CUT_RED_SANDSTONE_DOUBLE_SLAB,
                CUT_SANDSTONE_DOUBLE_SLAB,
                DARK_OAK_DOUBLE_SLAB,
                DARK_PRISMARINE_DOUBLE_SLAB,
                DEEPSLATE_BRICK_DOUBLE_SLAB,
                DEEPSLATE_TILE_DOUBLE_SLAB,
                DIORITE_DOUBLE_SLAB,
                END_STONE_BRICK_DOUBLE_SLAB,
                GRANITE_DOUBLE_SLAB,
                JUNGLE_DOUBLE_SLAB,
                MANGROVE_DOUBLE_SLAB,
                MOSSY_COBBLESTONE_DOUBLE_SLAB,
                MOSSY_STONE_BRICK_DOUBLE_SLAB,
                MUD_BRICK_DOUBLE_SLAB,
                NETHER_BRICK_DOUBLE_SLAB,
                OAK_DOUBLE_SLAB,
                PALE_OAK_DOUBLE_SLAB,
                POPLAR_DOUBLE_SLAB,
                PETRIFIED_OAK_DOUBLE_SLAB,
                POLISHED_ANDESITE_DOUBLE_SLAB,
                POLISHED_BLACKSTONE_BRICK_DOUBLE_SLAB,
                POLISHED_BLACKSTONE_DOUBLE_SLAB,
                POLISHED_CINNABAR_DOUBLE_SLAB,
                POLISHED_DEEPSLATE_DOUBLE_SLAB,
                POLISHED_DIORITE_DOUBLE_SLAB,
                POLISHED_GRANITE_DOUBLE_SLAB,
                POLISHED_SULFUR_DOUBLE_SLAB,
                POLISHED_TUFF_DOUBLE_SLAB,
                PRISMARINE_BRICK_DOUBLE_SLAB,
                PRISMARINE_DOUBLE_SLAB,
                PURPUR_DOUBLE_SLAB,
                QUARTZ_DOUBLE_SLAB,
                RED_NETHER_BRICK_DOUBLE_SLAB,
                RED_SANDSTONE_DOUBLE_SLAB,
                RESIN_BRICK_DOUBLE_SLAB,
                SANDSTONE_DOUBLE_SLAB,
                SMOOTH_QUARTZ_DOUBLE_SLAB,
                SMOOTH_RED_SANDSTONE_DOUBLE_SLAB,
                SMOOTH_SANDSTONE_DOUBLE_SLAB,
                SMOOTH_STONE_DOUBLE_SLAB,
                SPRUCE_DOUBLE_SLAB,
                STONE_BRICK_DOUBLE_SLAB,
                STONE_DOUBLE_SLAB,
                SULFUR_BRICK_DOUBLE_SLAB,
                SULFUR_DOUBLE_SLAB,
                TUFF_BRICK_DOUBLE_SLAB,
                TUFF_DOUBLE_SLAB,
                WARPED_DOUBLE_SLAB
        );
    }

    private static void initBed() {
        tag(BEDS, BlockTypes.BED, STRAW_BED);
    }

    private static void initDoor() {
        tag(DOOR,
                ACACIA_DOOR,
                BAMBOO_DOOR,
                BIRCH_DOOR,
                CHERRY_DOOR,
                CRIMSON_DOOR,
                DARK_OAK_DOOR,
                IRON_DOOR,
                JUNGLE_DOOR,
                MANGROVE_DOOR,
                OAK_DOOR,
                PALE_OAK_DOOR,
                POPLAR_DOOR,
                SPRUCE_DOOR,
                WARPED_DOOR
        );
    }

    private static void initTrapdoor() {
        tag(TRAPDOOR,
                ACACIA_TRAPDOOR,
                BAMBOO_TRAPDOOR,
                BIRCH_TRAPDOOR,
                CHERRY_TRAPDOOR,
                CRIMSON_TRAPDOOR,
                DARK_OAK_TRAPDOOR,
                IRON_TRAPDOOR,
                JUNGLE_TRAPDOOR,
                MANGROVE_TRAPDOOR,
                OAK_TRAPDOOR,
                PALE_OAK_TRAPDOOR,
                POPLAR_TRAPDOOR,
                SPRUCE_TRAPDOOR,
                WARPED_TRAPDOOR
        );
    }

    private static void initLiquid() {
        tag(LIQUID,
                FLOWING_LAVA,
                FLOWING_WATER,
                LAVA,
                WATER
        );
    }

    private static void initCrops() {
        tag(CROPS,
                BAMBOO,
                BEETROOT,
                BROWN_MUSHROOM,
                CACTUS,
                CARROTS,
                CHORUS_PLANT,
                COCOA,
                KELP,
                MELON_STEM,
                NETHER_WART,
                POTATOES,
                PUMPKIN_STEM,
                RED_MUSHROOM,
                REEDS,
                SEA_PICKLE,
                SWEET_BERRY_BUSH,
                WHEAT
        );
    }

    private static void initBars() {
        tag(BARS,
                COPPER_BARS, EXPOSED_COPPER_BARS, IRON_BARS, OXIDIZED_COPPER_BARS,
                WAXED_COPPER_BARS, WAXED_EXPOSED_COPPER_BARS, WAXED_OXIDIZED_COPPER_BARS,
                WAXED_WEATHERED_COPPER_BARS, WEATHERED_COPPER_BARS
        );

        tag(GLASS_PANES,
                BLACK_STAINED_GLASS_PANE, BLUE_STAINED_GLASS_PANE, BROWN_STAINED_GLASS_PANE,
                CYAN_STAINED_GLASS_PANE, GLASS_PANE, GRAY_STAINED_GLASS_PANE, GREEN_STAINED_GLASS_PANE,
                HARD_BLACK_STAINED_GLASS_PANE, HARD_BLUE_STAINED_GLASS_PANE, HARD_BROWN_STAINED_GLASS_PANE,
                HARD_CYAN_STAINED_GLASS_PANE, HARD_GLASS_PANE, HARD_GRAY_STAINED_GLASS_PANE,
                HARD_GREEN_STAINED_GLASS_PANE, HARD_LIGHT_BLUE_STAINED_GLASS_PANE, HARD_LIGHT_GRAY_STAINED_GLASS_PANE,
                HARD_LIME_STAINED_GLASS_PANE, HARD_MAGENTA_STAINED_GLASS_PANE, HARD_ORANGE_STAINED_GLASS_PANE,
                HARD_PINK_STAINED_GLASS_PANE, HARD_PURPLE_STAINED_GLASS_PANE, HARD_RED_STAINED_GLASS_PANE,
                HARD_WHITE_STAINED_GLASS_PANE, HARD_YELLOW_STAINED_GLASS_PANE,
                LIGHT_BLUE_STAINED_GLASS_PANE, LIGHT_GRAY_STAINED_GLASS_PANE, LIME_STAINED_GLASS_PANE,
                MAGENTA_STAINED_GLASS_PANE, ORANGE_STAINED_GLASS_PANE,
                PINK_STAINED_GLASS_PANE, PURPLE_STAINED_GLASS_PANE, RED_STAINED_GLASS_PANE,
                WHITE_STAINED_GLASS_PANE, YELLOW_STAINED_GLASS_PANE
        );
    }

    private static void initWalls() {
        tag(WALLS, CALCITE_WALL, PACKED_ICE_BRICK_WALL, POLISHED_CALCITE_WALL,
                POLISHED_CALCITE_BRICK_WALL, SNOW_BRICK_WALL);
        tag(WALLS,
                ANDESITE_WALL,
                BLACKSTONE_WALL,
                BORDER_BLOCK,
                BRICK_WALL,
                CINNABAR_BRICK_WALL,
                CINNABAR_WALL,
                COBBLED_DEEPSLATE_WALL,
                COBBLESTONE_WALL,
                DEEPSLATE_BRICK_WALL,
                DEEPSLATE_TILE_WALL,
                DIORITE_WALL,
                END_STONE_BRICK_WALL,
                GRANITE_WALL,
                MOSSY_COBBLESTONE_WALL,
                MOSSY_STONE_BRICK_WALL,
                MUD_BRICK_WALL,
                NETHER_BRICK_WALL,
                POLISHED_BLACKSTONE_BRICK_WALL,
                POLISHED_BLACKSTONE_WALL,
                POLISHED_CINNABAR_WALL,
                POLISHED_DEEPSLATE_WALL,
                POLISHED_SULFUR_WALL,
                POLISHED_TUFF_WALL,
                PRISMARINE_WALL,
                RED_NETHER_BRICK_WALL,
                RED_SANDSTONE_WALL,
                RESIN_BRICK_WALL,
                SANDSTONE_WALL,
                STONE_BRICK_WALL,
                SULFUR_BRICK_WALL,
                SULFUR_WALL,
                TUFF_BRICK_WALL,
                TUFF_WALL
        );
    }

    private static void initWallPostOverride() {
        tag(WALL_POST_OVERRIDE,
                ACACIA_STANDING_SIGN,
                ACACIA_WALL_SIGN,
                BAMBOO_STANDING_SIGN,
                BAMBOO_WALL_SIGN,
                BIRCH_STANDING_SIGN,
                BIRCH_WALL_SIGN,
                CACTUS_FLOWER,
                CHERRY_STANDING_SIGN,
                CHERRY_WALL_SIGN,
                COLORED_TORCH_BLUE,
                COLORED_TORCH_GREEN,
                COLORED_TORCH_PURPLE,
                COLORED_TORCH_RED,
                COPPER_TORCH,
                CRIMSON_STANDING_SIGN,
                CRIMSON_WALL_SIGN,
                DARKOAK_STANDING_SIGN,
                DARKOAK_WALL_SIGN,
                JUNGLE_STANDING_SIGN,
                JUNGLE_WALL_SIGN,
                MANGROVE_STANDING_SIGN,
                MANGROVE_WALL_SIGN,
                OAK_STANDING_SIGN,
                OAK_WALL_SIGN,
                PALE_OAK_STANDING_SIGN,
                PALE_OAK_WALL_SIGN,
                POPLAR_STANDING_SIGN,
                POPLAR_WALL_SIGN,
                REDSTONE_TORCH,
                SOUL_TORCH,
                SPRUCE_STANDING_SIGN,
                SPRUCE_WALL_SIGN,
                STANDING_BANNER,
                TORCH,
                TRIP_WIRE,
                UNDERWATER_TORCH,
                UNLIT_REDSTONE_TORCH,
                WALL_BANNER,
                WARPED_STANDING_SIGN,
                WARPED_WALL_SIGN
        );
        inherit(WALL_POST_OVERRIDE, PRESSURE_PLATE);
    }

    private static void initSign() {
        tag(SIGN,
                ACACIA_HANGING_SIGN,
                ACACIA_STANDING_SIGN,
                ACACIA_WALL_SIGN,
                BAMBOO_HANGING_SIGN,
                BAMBOO_STANDING_SIGN,
                BAMBOO_WALL_SIGN,
                BIRCH_HANGING_SIGN,
                BIRCH_STANDING_SIGN,
                BIRCH_WALL_SIGN,
                CHERRY_HANGING_SIGN,
                CHERRY_STANDING_SIGN,
                CHERRY_WALL_SIGN,
                CRIMSON_HANGING_SIGN,
                CRIMSON_STANDING_SIGN,
                CRIMSON_WALL_SIGN,
                DARKOAK_STANDING_SIGN,
                DARKOAK_WALL_SIGN,
                DARK_OAK_HANGING_SIGN,
                JUNGLE_HANGING_SIGN,
                JUNGLE_STANDING_SIGN,
                JUNGLE_WALL_SIGN,
                MANGROVE_HANGING_SIGN,
                MANGROVE_STANDING_SIGN,
                MANGROVE_WALL_SIGN,
                OAK_HANGING_SIGN,
                OAK_STANDING_SIGN,
                OAK_WALL_SIGN,
                PALE_OAK_HANGING_SIGN,
                PALE_OAK_STANDING_SIGN,
                PALE_OAK_WALL_SIGN,
                POPLAR_HANGING_SIGN,
                POPLAR_STANDING_SIGN,
                POPLAR_WALL_SIGN,
                SPRUCE_HANGING_SIGN,
                SPRUCE_STANDING_SIGN,
                SPRUCE_WALL_SIGN,
                WARPED_HANGING_SIGN,
                WARPED_STANDING_SIGN,
                WARPED_WALL_SIGN
        );
    }

    private static void initStem() {
        tag(STEM,
                MELON_STEM,
                PUMPKIN_STEM
        );
    }

    private static void initButton() {
        tag(BUTTON,
                ACACIA_BUTTON,
                BAMBOO_BUTTON,
                BIRCH_BUTTON,
                CHERRY_BUTTON,
                CRIMSON_BUTTON,
                DARK_OAK_BUTTON,
                JUNGLE_BUTTON,
                MANGROVE_BUTTON,
                OAK_BUTTON,
                PALE_OAK_BUTTON,
                POLISHED_BLACKSTONE_BUTTON,
                POPLAR_BUTTON,
                SPRUCE_BUTTON,
                STONE_BUTTON,
                WARPED_BUTTON
        );
    }

    private static void initPressurePlate() {
        tag(PRESSURE_PLATE,
                ACACIA_PRESSURE_PLATE,
                BAMBOO_PRESSURE_PLATE,
                BIRCH_PRESSURE_PLATE,
                CHERRY_PRESSURE_PLATE,
                CRIMSON_PRESSURE_PLATE,
                DARK_OAK_PRESSURE_PLATE,
                HEAVY_WEIGHTED_PRESSURE_PLATE,
                JUNGLE_PRESSURE_PLATE,
                LIGHT_WEIGHTED_PRESSURE_PLATE,
                MANGROVE_PRESSURE_PLATE,
                OAK_PRESSURE_PLATE,
                PALE_OAK_PRESSURE_PLATE,
                POLISHED_BLACKSTONE_PRESSURE_PLATE,
                POPLAR_PRESSURE_PLATE,
                SPRUCE_PRESSURE_PLATE,
                STONE_PRESSURE_PLATE,
                WARPED_PRESSURE_PLATE
        );
    }

    private static void initRail() {
        tag(BlockTags.RAIL,
                ACTIVATOR_RAIL,
                DETECTOR_RAIL,
                GOLDEN_RAIL,
                BlockTypes.RAIL
        );
    }

    private static void initClimbing() {
        tag(CAN_GLIDE_THROUGH,
                CAVE_VINES,
                CAVE_VINES_BODY_WITH_BERRIES,
                CAVE_VINES_HEAD_WITH_BERRIES,
                TWISTING_VINES,
                VINE,
                WEEPING_VINES
        );
        inherit(CLIMBABLE, CAN_GLIDE_THROUGH);
        tag(CLIMBABLE, LADDER, SCAFFOLDING);
        inherit(FALL_DAMAGE_RESETTING, CLIMBABLE);
        tag(FALL_DAMAGE_RESETTING, SWEET_BERRY_BUSH, WEB);
    }

    private static void initGround() {
        tag(GROUND,
                COARSE_DIRT,
                DIRT,
                FARMLAND,
                GRASS_BLOCK,
                MUD,
                MUDDY_MANGROVE_ROOTS,
                MYCELIUM,
                PODZOL
        );
    }

    private static void initFence() {
        tag(FENCE,
                ACACIA_FENCE,
                BAMBOO_FENCE,
                BIRCH_FENCE,
                CHERRY_FENCE,
                CRIMSON_FENCE,
                DARK_OAK_FENCE,
                JUNGLE_FENCE,
                MANGROVE_FENCE,
                NETHER_BRICK_FENCE,
                OAK_FENCE,
                PALE_OAK_FENCE,
                POPLAR_FENCE,
                SPRUCE_FENCE,
                WARPED_FENCE
        );
        tag(WOODEN_FENCE,
                ACACIA_FENCE,
                BAMBOO_FENCE,
                BIRCH_FENCE,
                CHERRY_FENCE,
                CRIMSON_FENCE,
                DARK_OAK_FENCE,
                JUNGLE_FENCE,
                MANGROVE_FENCE,
                OAK_FENCE,
                PALE_OAK_FENCE,
                POPLAR_FENCE,
                SPRUCE_FENCE,
                WARPED_FENCE
        );
    }

    private static void initFenceGate() {
        tag(FENCE_GATE,
                ACACIA_FENCE_GATE,
                BAMBOO_FENCE_GATE,
                BIRCH_FENCE_GATE,
                CHERRY_FENCE_GATE,
                CRIMSON_FENCE_GATE,
                DARK_OAK_FENCE_GATE,
                JUNGLE_FENCE_GATE,
                MANGROVE_FENCE_GATE,
                OAK_FENCE_GATE,
                PALE_OAK_FENCE_GATE,
                POPLAR_FENCE_GATE,
                SPRUCE_FENCE_GATE,
                WARPED_FENCE_GATE
        );
    }

    private static void initWool() {
        tag(WOOL,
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
    }

    private static void initVibrations() {
        inherit(OCCLUDES_VIBRATION_SIGNALS, WOOL);
        inherit(DAMPENS_VIBRATIONS, WOOL);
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
        tag(VIBRATION_RESONATORS, AMETHYST_BLOCK);
    }

    private static void initLog() {
        tag(LOG,
                ACACIA_LOG,
                ACACIA_WOOD,
                BIRCH_LOG,
                BIRCH_WOOD,
                CHERRY_LOG,
                CHERRY_WOOD,
                CRIMSON_HYPHAE,
                CRIMSON_STEM,
                DARK_OAK_LOG,
                DARK_OAK_WOOD,
                JUNGLE_LOG,
                JUNGLE_WOOD,
                MANGROVE_LOG,
                MANGROVE_WOOD,
                OAK_LOG,
                OAK_WOOD,
                PALE_OAK_LOG,
                PALE_OAK_WOOD,
                POPLAR_LOG,
                POPLAR_WOOD,
                SPRUCE_LOG,
                SPRUCE_WOOD,
                STRIPPED_ACACIA_LOG,
                STRIPPED_ACACIA_WOOD,
                STRIPPED_BIRCH_LOG,
                STRIPPED_BIRCH_WOOD,
                STRIPPED_CHERRY_LOG,
                STRIPPED_CHERRY_WOOD,
                STRIPPED_CRIMSON_HYPHAE,
                STRIPPED_CRIMSON_STEM,
                STRIPPED_DARK_OAK_LOG,
                STRIPPED_DARK_OAK_WOOD,
                STRIPPED_JUNGLE_LOG,
                STRIPPED_JUNGLE_WOOD,
                STRIPPED_MANGROVE_LOG,
                STRIPPED_MANGROVE_WOOD,
                STRIPPED_OAK_LOG,
                STRIPPED_OAK_WOOD,
                STRIPPED_PALE_OAK_LOG,
                STRIPPED_PALE_OAK_WOOD,
                STRIPPED_POPLAR_LOG,
                STRIPPED_POPLAR_WOOD,
                STRIPPED_SPRUCE_LOG,
                STRIPPED_SPRUCE_WOOD,
                STRIPPED_WARPED_HYPHAE,
                STRIPPED_WARPED_STEM,
                WARPED_HYPHAE,
                WARPED_STEM
        );
    }

    private static void initPlanks() {
        tag(PLANKS,
                ACACIA_PLANKS,
                BAMBOO_MOSAIC,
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

    private static void initSapling() {
        tag(SAPLING,
                ACACIA_SAPLING,
                BAMBOO_SAPLING,
                BIRCH_SAPLING,
                CHERRY_SAPLING,
                DARK_OAK_SAPLING,
                JUNGLE_SAPLING,
                OAK_SAPLING,
                PALE_OAK_SAPLING,
                POPLAR_SAPLING,
                SPRUCE_SAPLING
        );
    }

    private static void initLeaves() {
        tag(LEAVES,
                ACACIA_LEAVES,
                AZALEA_LEAVES,
                AZALEA_LEAVES_FLOWERED,
                BIRCH_LEAVES,
                CHERRY_LEAVES,
                DARK_OAK_LEAVES,
                JUNGLE_LEAVES,
                MANGROVE_LEAVES,
                OAK_LEAVES,
                ORANGE_POPLAR_LEAVES,
                PALE_OAK_LEAVES,
                RED_POPLAR_LEAVES,
                SPRUCE_LEAVES,
                YELLOW_POPLAR_LEAVES
        );
    }

    private static void initShearsMining() {
        inherit(SHEARS_EXTREME_BREAKING_SPEED, LEAVES);
        inherit(SHEARS_MAJOR_BREAKING_SPEED, WOOL);
        tag(SHEARS_MINOR_BREAKING_SPEED, GLOW_LICHEN, VINE);
    }

    private static void initMineableWithShovel() {
        tag(MINEABLE_WITH_SHOVEL, SNOW_BRICKS, SNOW_BRICK_WALL);
        tag(MINEABLE_WITH_SHOVEL,
                CLAY, DIRT, COARSE_DIRT, PODZOL, FARMLAND, GRASS_BLOCK, GRAVEL, MYCELIUM,
                BlockTypes.SAND, RED_SAND, SNOW, SNOW_LAYER, SOUL_SAND, GRASS_PATH, SOUL_SOIL,
                DIRT_WITH_ROOTS, MUDDY_MANGROVE_ROOTS, MUD, SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL,
                BLACK_CONCRETE_POWDER, BLUE_CONCRETE_POWDER, BROWN_CONCRETE_POWDER,
                CYAN_CONCRETE_POWDER, GRAY_CONCRETE_POWDER, GREEN_CONCRETE_POWDER,
                LIGHT_BLUE_CONCRETE_POWDER, LIGHT_GRAY_CONCRETE_POWDER, LIME_CONCRETE_POWDER,
                MAGENTA_CONCRETE_POWDER, ORANGE_CONCRETE_POWDER, PINK_CONCRETE_POWDER,
                PURPLE_CONCRETE_POWDER, RED_CONCRETE_POWDER, WHITE_CONCRETE_POWDER,
                YELLOW_CONCRETE_POWDER
        );
    }

    private static void initMineableWithPickaxe() {
        tag(MINEABLE_WITH_PICKAXE, BRITTLE_ICE, CALCITE_PILLAR, CHISELED_PACKED_ICE, CHISELED_SOULSHALE,
                PACKED_ICE_BRICKS, POLISHED_CALCITE, POLISHED_CALCITE_BRICKS);
        tag(MINEABLE_WITH_PICKAXE,
                ANCIENT_DEBRIS,
                ANDESITE,
                BASALT,
                BLAST_FURNACE,
                BLUE_ICE,
                BREWING_STAND,
                BRICK_BLOCK,
                BRICK_STAIRS,
                CHISELED_SANDSTONE,
                CHISELED_STONE_BRICKS,
                COAL_ORE,
                COBBLESTONE,
                COBBLESTONE_STAIRS,
                COPPER_ORE,
                CRACKED_STONE_BRICKS,
                CRAFTER,
                CRYING_OBSIDIAN,
                CUT_SANDSTONE,
                DEEPSLATE,
                DEEPSLATE_COAL_ORE,
                DEEPSLATE_COPPER_ORE,
                DEEPSLATE_DIAMOND_ORE,
                DEEPSLATE_EMERALD_ORE,
                DEEPSLATE_GOLD_ORE,
                DEEPSLATE_IRON_ORE,
                DEEPSLATE_LAPIS_ORE,
                DEEPSLATE_REDSTONE_ORE,
                DIAMOND_BLOCK,
                DIAMOND_ORE,
                DIORITE,
                DISPENSER,
                EMERALD_BLOCK,
                EMERALD_ORE,
                ENCHANTING_TABLE,
                ENDER_CHEST,
                END_STONE,
                FURNACE,
                GOLD_BLOCK,
                GOLD_ORE,
                GRANITE,
                GRINDSTONE,
                HEAVY_WEIGHTED_PRESSURE_PLATE,
                ICE,
                INFESTED_CHISELED_STONE_BRICKS,
                INFESTED_COBBLESTONE,
                INFESTED_CRACKED_STONE_BRICKS,
                INFESTED_DEEPSLATE,
                INFESTED_MOSSY_STONE_BRICKS,
                INFESTED_STONE,
                INFESTED_STONE_BRICKS,
                IRON_BLOCK,
                IRON_DOOR,
                IRON_ORE,
                LAPIS_BLOCK,
                LAPIS_ORE,
                LIGHT_WEIGHTED_PRESSURE_PLATE,
                LIT_BLAST_FURNACE,
                LIT_FURNACE,
                LIT_SMOKER,
                MOSSY_COBBLESTONE,
                MOSSY_STONE_BRICKS,
                NETHERITE_BLOCK,
                NETHERRACK,
                NETHER_BRICK,
                NETHER_BRICK_FENCE,
                NETHER_BRICK_STAIRS,
                NETHER_GOLD_ORE,
                OBSIDIAN,
                PACKED_ICE,
                POLISHED_ANDESITE,
                POLISHED_BASALT,
                POLISHED_DIORITE,
                POLISHED_GRANITE,
                RAW_COPPER_BLOCK,
                RAW_GOLD_BLOCK,
                RAW_IRON_BLOCK,
                REDSTONE_BLOCK,
                REDSTONE_ORE,
                RESPAWN_ANCHOR,
                SANDSTONE,
                SANDSTONE_STAIRS,
                SMOKER,
                STONE,
                STONE_BRICKS,
                STONE_BRICK_STAIRS,
                STONE_PRESSURE_PLATE,
                TUFF
        );
        tag(MINEABLE_WITH_PICKAXE, values(WALLS).stream()
                .filter(type -> type != SNOW_BRICK_WALL)
                .toArray(BlockType[]::new));
        for (BlockType chest : VanillaCopperBlocks.family(COPPER_CHEST)) {
            tag(MINEABLE_WITH_PICKAXE, chest);
        }
    }

    private static void initMineableWithAxe() {
        tag(MINEABLE_WITH_AXE,
                BAMBOO,
                BAMBOO_MOSAIC,
                BAMBOO_MOSAIC_SLAB,
                BAMBOO_MOSAIC_STAIRS,
                BARREL,
                BEEHIVE,
                BEE_NEST,
                BIG_DRIPLEAF,
                BOOKSHELF,
                BROWN_MUSHROOM_BLOCK,
                CAMPFIRE,
                CARTOGRAPHY_TABLE,
                CARVED_PUMPKIN,
                CHEST,
                CHISELED_BOOKSHELF,
                CHORUS_FLOWER,
                CHORUS_PLANT,
                COCOA,
                COMPOSTER,
                CRAFTING_TABLE,
                CREAKING_HEART,
                DAYLIGHT_DETECTOR,
                DAYLIGHT_DETECTOR_INVERTED,
                FLETCHING_TABLE,
                GLOW_LICHEN,
                JUKEBOX,
                LADDER,
                LECTERN,
                LOOM,
                MANGROVE_ROOTS,
                MUSHROOM_STEM,
                NOTE_BLOCK,
                PUMPKIN,
                RED_MUSHROOM_BLOCK,
                SMITHING_TABLE,
                SOUL_CAMPFIRE,
                TRAPPED_CHEST,
                VINE
        );
        inherit(MINEABLE_WITH_AXE, FENCE_GATE, LOG, PLANKS, SIGN);
    }

    private static void initMineableWithHoe() {
        tag(MINEABLE_WITH_HOE,
                CALIBRATED_SCULK_SENSOR,
                DRIED_KELP_BLOCK,
                HANGING_ROOTS,
                HAY_BLOCK,
                LEAF_LITTER,
                MOSS_BLOCK,
                MOSS_CARPET,
                NETHER_WART_BLOCK,
                PALE_MOSS_BLOCK,
                PALE_MOSS_CARPET,
                PINK_PETALS,
                SCULK,
                SCULK_CATALYST,
                SCULK_SENSOR,
                SCULK_SHRIEKER,
                SCULK_VEIN,
                SHROOMLIGHT,
                SPONGE,
                TARGET,
                WARPED_WART_BLOCK,
                WET_SPONGE
        );
        inherit(MINEABLE_WITH_HOE, LEAVES);
    }

    private static void initSwordMining() {
        tag(SWORD_EFFICIENT, BAMBOO, BAMBOO_SAPLING, WEB);
        tag(SWORD_INSTANTLY_MINES, BAMBOO, BAMBOO_SAPLING);
    }

    private static void initToolTierRequirements() {
        tag(NEEDS_DIAMOND_TOOL,
                ANCIENT_DEBRIS,
                CRYING_OBSIDIAN,
                NETHERITE_BLOCK,
                OBSIDIAN,
                RESPAWN_ANCHOR
        );

        tag(NEEDS_IRON_TOOL,
                DEEPSLATE_DIAMOND_ORE,
                DEEPSLATE_EMERALD_ORE,
                DEEPSLATE_GOLD_ORE,
                DEEPSLATE_REDSTONE_ORE,
                DIAMOND_BLOCK,
                DIAMOND_ORE,
                EMERALD_BLOCK,
                EMERALD_ORE,
                GOLD_BLOCK,
                GOLD_ORE,
                RAW_GOLD_BLOCK,
                REDSTONE_ORE
        );

        tag(NEEDS_STONE_TOOL,
                COPPER_ORE,
                CRAFTER,
                DEEPSLATE_COPPER_ORE,
                DEEPSLATE_IRON_ORE,
                DEEPSLATE_LAPIS_ORE,
                IRON_BLOCK,
                IRON_ORE,
                LAPIS_BLOCK,
                LAPIS_ORE,
                RAW_COPPER_BLOCK,
                RAW_IRON_BLOCK
        );

        tag(INCORRECT_FOR_NETHERITE_TOOL);
        tag(INCORRECT_FOR_DIAMOND_TOOL);
        inherit(INCORRECT_FOR_IRON_TOOL, NEEDS_DIAMOND_TOOL);
        inherit(INCORRECT_FOR_STONE_TOOL, NEEDS_DIAMOND_TOOL, NEEDS_IRON_TOOL);
        inherit(INCORRECT_FOR_COPPER_TOOL, NEEDS_DIAMOND_TOOL, NEEDS_IRON_TOOL);
        inherit(INCORRECT_FOR_GOLD_TOOL, NEEDS_DIAMOND_TOOL, NEEDS_IRON_TOOL, NEEDS_STONE_TOOL);
        inherit(INCORRECT_FOR_WOODEN_TOOL, NEEDS_DIAMOND_TOOL, NEEDS_IRON_TOOL, NEEDS_STONE_TOOL);
    }

    private static void initShulkerBox() {
        tag(SHULKER_BOXES,
                UNDYED_SHULKER_BOX,
                WHITE_SHULKER_BOX,
                ORANGE_SHULKER_BOX,
                MAGENTA_SHULKER_BOX,
                LIGHT_BLUE_SHULKER_BOX,
                YELLOW_SHULKER_BOX,
                LIME_SHULKER_BOX,
                PINK_SHULKER_BOX,
                GRAY_SHULKER_BOX,
                LIGHT_GRAY_SHULKER_BOX,
                CYAN_SHULKER_BOX,
                PURPLE_SHULKER_BOX,
                BLUE_SHULKER_BOX,
                BROWN_SHULKER_BOX,
                GREEN_SHULKER_BOX,
                RED_SHULKER_BOX,
                BLACK_SHULKER_BOX
        );
    }

    private record ResolvedBlockTag(BlockTagKey key, Set<BlockType> values) implements BlockTag {
        @Override
        public BlockTagKey getKey() {
            return this.key;
        }

        @Override
        public boolean isTagged(BlockType type) {
            return this.values.contains(type);
        }

        @Override
        public Set<BlockType> getValues() {
            return this.values;
        }
    }
}
