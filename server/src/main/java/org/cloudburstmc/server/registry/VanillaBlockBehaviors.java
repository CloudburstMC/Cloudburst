package org.cloudburstmc.server.registry;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.component.ComponentBuilder;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.server.block.BlockVariantProperty;
import org.cloudburstmc.server.block.BlockVariants;
import org.cloudburstmc.server.block.CloudBlockType;
import org.cloudburstmc.server.block.SlabFamily;
import org.cloudburstmc.server.block.component.*;
import org.cloudburstmc.server.block.util.Pistons;
import org.cloudburstmc.server.block.util.PressurePlate;
import org.cloudburstmc.server.block.util.PressurePlateSensitivity;
import org.cloudburstmc.server.block.util.TripwireCalculator;
import org.cloudburstmc.server.inventory.ItemTransfer;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.math.CubicBezierEasing;
import org.cloudburstmc.server.math.PeriodicKeyframeTrack;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.cloudburstmc.api.block.BlockTypes.*;

/**
 * Configures server behavior for vanilla block types.
 */
@UtilityClass
public class VanillaBlockBehaviors {

    /**
     * Blocks stored as an off and an on type.
     */
    private static final List<BlockVariants> BLOCK_VARIANTS = List.of(
            new BlockVariants(UNLIT_REDSTONE_TORCH, REDSTONE_TORCH, BlockVariantProperty.LIT),
            new BlockVariants(UNPOWERED_REPEATER, POWERED_REPEATER, BlockVariantProperty.POWERED),
            new BlockVariants(UNPOWERED_COMPARATOR, POWERED_COMPARATOR, BlockVariantProperty.POWERED),
            new BlockVariants(REDSTONE_LAMP, LIT_REDSTONE_LAMP, BlockVariantProperty.LIT),
            new BlockVariants(DAYLIGHT_DETECTOR, DAYLIGHT_DETECTOR_INVERTED, BlockVariantProperty.INVERTED),
            new BlockVariants(REDSTONE_ORE, LIT_REDSTONE_ORE, BlockVariantProperty.LIT),
            new BlockVariants(DEEPSLATE_REDSTONE_ORE, LIT_DEEPSLATE_REDSTONE_ORE, BlockVariantProperty.LIT),
            new BlockVariants(FURNACE, LIT_FURNACE, BlockVariantProperty.LIT),
            new BlockVariants(BLAST_FURNACE, LIT_BLAST_FURNACE, BlockVariantProperty.LIT),
            new BlockVariants(SMOKER, LIT_SMOKER, BlockVariantProperty.LIT)
    );

    private static final List<BlockType> COPPER_BULBS = List.of(
            COPPER_BULB, EXPOSED_COPPER_BULB, OXIDIZED_COPPER_BULB, WEATHERED_COPPER_BULB,
            WAXED_COPPER_BULB, WAXED_EXPOSED_COPPER_BULB, WAXED_OXIDIZED_COPPER_BULB, WAXED_WEATHERED_COPPER_BULB
    );

    /**
     * Full blocks that do not pass strong signals on to their neighbors.
     */
    private static final List<BlockType> NON_CONDUCTORS = List.of(
            BAMBOO, BEACON, BRITTLE_ICE, CHORUS_FLOWER, FROSTED_ICE, GLASS, GLOWSTONE, HARD_GLASS, ICE, ICE_CRYSTAL, ICICLE,
            MOVING_BLOCK, OBSERVER, PISTON, POINTED_DRIPSTONE, POWDER_SNOW, REDSTONE_BLOCK, SCAFFOLDING,
            SEA_LANTERN, STICKY_PISTON, SULFUR_SPIKE, TINTED_GLASS, TNT, UNDERWATER_TNT,
            BLACK_STAINED_GLASS, BLUE_STAINED_GLASS, BROWN_STAINED_GLASS, CYAN_STAINED_GLASS, GRAY_STAINED_GLASS,
            GREEN_STAINED_GLASS, LIGHT_BLUE_STAINED_GLASS, LIGHT_GRAY_STAINED_GLASS, LIME_STAINED_GLASS,
            MAGENTA_STAINED_GLASS, ORANGE_STAINED_GLASS, PINK_STAINED_GLASS, PURPLE_STAINED_GLASS, RED_STAINED_GLASS,
            WHITE_STAINED_GLASS, YELLOW_STAINED_GLASS,
            HARD_BLACK_STAINED_GLASS, HARD_BLUE_STAINED_GLASS, HARD_BROWN_STAINED_GLASS, HARD_CYAN_STAINED_GLASS,
            HARD_GRAY_STAINED_GLASS, HARD_GREEN_STAINED_GLASS, HARD_LIGHT_BLUE_STAINED_GLASS, HARD_LIGHT_GRAY_STAINED_GLASS,
            HARD_LIME_STAINED_GLASS, HARD_MAGENTA_STAINED_GLASS, HARD_ORANGE_STAINED_GLASS, HARD_PINK_STAINED_GLASS,
            HARD_PURPLE_STAINED_GLASS, HARD_RED_STAINED_GLASS, HARD_WHITE_STAINED_GLASS, HARD_YELLOW_STAINED_GLASS,
            COPPER_BULB, EXPOSED_COPPER_BULB, OXIDIZED_COPPER_BULB, WEATHERED_COPPER_BULB,
            WAXED_COPPER_BULB, WAXED_EXPOSED_COPPER_BULB, WAXED_OXIDIZED_COPPER_BULB, WAXED_WEATHERED_COPPER_BULB,
            COPPER_GRATE, EXPOSED_COPPER_GRATE, OXIDIZED_COPPER_GRATE, WEATHERED_COPPER_GRATE,
            WAXED_COPPER_GRATE, WAXED_EXPOSED_COPPER_GRATE, WAXED_OXIDIZED_COPPER_GRATE, WAXED_WEATHERED_COPPER_GRATE
    );

    /**
     * Blocks without a full collision shape that still pass strong signals on.
     */
    private static final List<BlockType> FORCED_CONDUCTORS = List.of(MUD, SOUL_SAND);

    /**
     * Doors and trapdoors that only a signal opens.
     */
    private static final List<BlockType> SIGNAL_ONLY_OPENABLES = List.of(IRON_DOOR, IRON_TRAPDOOR);

    /**
     * The sun angle in degrees over the overworld day, from zero at noon to a full turn by the
     * next noon.
     */
    private static final PeriodicKeyframeTrack SUN_ANGLE = new PeriodicKeyframeTrack(
            List.of(new PeriodicKeyframeTrack.Keyframe(6000, 360f), new PeriodicKeyframeTrack.Keyframe(6000, 0f)),
            24000, CubicBezierEasing.symmetric(0.362f, 0.241f));

    /**
     * Tripwire hooks and the wire strung between them.
     */
    private static final TripwireCalculator TRIPWIRE = new TripwireCalculator(TRIPWIRE_HOOK, TRIP_WIRE);

    /**
     * Pistons, the block that stands in for moving blocks, and the blocks that stick to what
     * they touch while moving.
     */
    public static final Pistons PISTONS = new Pistons(
            List.of(new Pistons.PistonType(PISTON, PISTON_ARM_COLLISION, false),
                    new Pistons.PistonType(STICKY_PISTON, STICKY_PISTON_ARM_COLLISION, true)),
            MOVING_BLOCK, Set.of(SLIME, HONEY_BLOCK), Set.of(SLIME), Set.of(HONEY_BLOCK));

    /**
     * How each pressure plate senses the entities on it.
     */
    private static final Map<BlockType, PressurePlate> PRESSURE_PLATES = Map.ofEntries(
            Map.entry(ACACIA_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(BAMBOO_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(BIRCH_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(CHERRY_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(CRIMSON_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(DARK_OAK_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(JUNGLE_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(MANGROVE_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(OAK_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(PALE_OAK_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(POPLAR_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(SPRUCE_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(WARPED_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.EVERYTHING)),
            Map.entry(STONE_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.MOBS)),
            Map.entry(POLISHED_BLACKSTONE_PRESSURE_PLATE, PressurePlate.binary(PressurePlateSensitivity.MOBS)),
            Map.entry(LIGHT_WEIGHTED_PRESSURE_PLATE, PressurePlate.weighted(15)),
            Map.entry(HEAVY_WEIGHTED_PRESSURE_PLATE, PressurePlate.weighted(150))
    );

    private static final List<BlockType> DOUBLE_PLANTS = List.of(
            LARGE_FERN, LILAC, PEONY, PITCHER_PLANT, ROSE_BUSH, SUNFLOWER, TALL_GRASS
    );

    private static final int FALL_PLACEMENT_DELAY = 2;
    private static final int FALL_NEIGHBOUR_DELAY = 1;
    private static final int MAXIMUM_FALL_DAMAGE = 40;

    private static final List<CoralFamily> CORALS = List.of(
            new CoralFamily(BRAIN_CORAL_BLOCK, DEAD_BRAIN_CORAL_BLOCK, BRAIN_CORAL, DEAD_BRAIN_CORAL,
                    BRAIN_CORAL_FAN, DEAD_BRAIN_CORAL_FAN, BRAIN_CORAL_WALL_FAN, DEAD_BRAIN_CORAL_WALL_FAN),
            new CoralFamily(BUBBLE_CORAL_BLOCK, DEAD_BUBBLE_CORAL_BLOCK, BUBBLE_CORAL, DEAD_BUBBLE_CORAL,
                    BUBBLE_CORAL_FAN, DEAD_BUBBLE_CORAL_FAN, BUBBLE_CORAL_WALL_FAN, DEAD_BUBBLE_CORAL_WALL_FAN),
            new CoralFamily(FIRE_CORAL_BLOCK, DEAD_FIRE_CORAL_BLOCK, FIRE_CORAL, DEAD_FIRE_CORAL,
                    FIRE_CORAL_FAN, DEAD_FIRE_CORAL_FAN, FIRE_CORAL_WALL_FAN, DEAD_FIRE_CORAL_WALL_FAN),
            new CoralFamily(HORN_CORAL_BLOCK, DEAD_HORN_CORAL_BLOCK, HORN_CORAL, DEAD_HORN_CORAL,
                    HORN_CORAL_FAN, DEAD_HORN_CORAL_FAN, HORN_CORAL_WALL_FAN, DEAD_HORN_CORAL_WALL_FAN),
            new CoralFamily(TUBE_CORAL_BLOCK, DEAD_TUBE_CORAL_BLOCK, TUBE_CORAL, DEAD_TUBE_CORAL,
                    TUBE_CORAL_FAN, DEAD_TUBE_CORAL_FAN, TUBE_CORAL_WALL_FAN, DEAD_TUBE_CORAL_WALL_FAN)
    );

    private static final Map<ItemType, BlockType> CANDLE_CAKES = Map.ofEntries(
            Map.entry(ItemTypes.CANDLE, CANDLE_CAKE),
            Map.entry(ItemTypes.BLACK_CANDLE, BLACK_CANDLE_CAKE),
            Map.entry(ItemTypes.BLUE_CANDLE, BLUE_CANDLE_CAKE),
            Map.entry(ItemTypes.BROWN_CANDLE, BROWN_CANDLE_CAKE),
            Map.entry(ItemTypes.CYAN_CANDLE, CYAN_CANDLE_CAKE),
            Map.entry(ItemTypes.GRAY_CANDLE, GRAY_CANDLE_CAKE),
            Map.entry(ItemTypes.GREEN_CANDLE, GREEN_CANDLE_CAKE),
            Map.entry(ItemTypes.LIGHT_BLUE_CANDLE, LIGHT_BLUE_CANDLE_CAKE),
            Map.entry(ItemTypes.LIGHT_GRAY_CANDLE, LIGHT_GRAY_CANDLE_CAKE),
            Map.entry(ItemTypes.LIME_CANDLE, LIME_CANDLE_CAKE),
            Map.entry(ItemTypes.MAGENTA_CANDLE, MAGENTA_CANDLE_CAKE),
            Map.entry(ItemTypes.ORANGE_CANDLE, ORANGE_CANDLE_CAKE),
            Map.entry(ItemTypes.PINK_CANDLE, PINK_CANDLE_CAKE),
            Map.entry(ItemTypes.PURPLE_CANDLE, PURPLE_CANDLE_CAKE),
            Map.entry(ItemTypes.RED_CANDLE, RED_CANDLE_CAKE),
            Map.entry(ItemTypes.WHITE_CANDLE, WHITE_CANDLE_CAKE),
            Map.entry(ItemTypes.YELLOW_CANDLE, YELLOW_CANDLE_CAKE)
    );

    private static final List<BlockType> NO_LOOT_BLOCKS = List.of(
            AIR, BARRIER, BEDROCK, BUDDING_AMETHYST, CAKE, CHAIN_COMMAND_BLOCK,
            COMMAND_BLOCK, END_GATEWAY, END_PORTAL, END_PORTAL_FRAME, FIRE, FROG_SPAWN,
            FROSTED_ICE, INVISIBLE_BEDROCK, JIGSAW,
            LIGHT_BLOCK_0, LIGHT_BLOCK_1, LIGHT_BLOCK_2, LIGHT_BLOCK_3,
            LIGHT_BLOCK_4, LIGHT_BLOCK_5, LIGHT_BLOCK_6, LIGHT_BLOCK_7,
            LIGHT_BLOCK_8, LIGHT_BLOCK_9, LIGHT_BLOCK_10, LIGHT_BLOCK_11,
            LIGHT_BLOCK_12, LIGHT_BLOCK_13, LIGHT_BLOCK_14, LIGHT_BLOCK_15,
            MOB_SPAWNER, MOVING_BLOCK, PISTON_ARM_COLLISION, PORTAL, POWDER_SNOW,
            REINFORCED_DEEPSLATE, REPEATING_COMMAND_BLOCK, SOUL_FIRE,
            STICKY_PISTON_ARM_COLLISION, STRUCTURE_BLOCK, STRUCTURE_VOID,
            SUSPICIOUS_GRAVEL, SUSPICIOUS_SAND, TRIAL_SPAWNER, VAULT
    );

    /**
     * Each standing sign and the wall sign it becomes against the side of a block.
     */
    private static final Map<BlockType, BlockType> SIGNS = Map.ofEntries(
            Map.entry(ACACIA_STANDING_SIGN, ACACIA_WALL_SIGN),
            Map.entry(BAMBOO_STANDING_SIGN, BAMBOO_WALL_SIGN),
            Map.entry(BIRCH_STANDING_SIGN, BIRCH_WALL_SIGN),
            Map.entry(CHERRY_STANDING_SIGN, CHERRY_WALL_SIGN),
            Map.entry(CRIMSON_STANDING_SIGN, CRIMSON_WALL_SIGN),
            Map.entry(DARKOAK_STANDING_SIGN, DARKOAK_WALL_SIGN),
            Map.entry(JUNGLE_STANDING_SIGN, JUNGLE_WALL_SIGN),
            Map.entry(MANGROVE_STANDING_SIGN, MANGROVE_WALL_SIGN),
            Map.entry(OAK_STANDING_SIGN, OAK_WALL_SIGN),
            Map.entry(PALE_OAK_STANDING_SIGN, PALE_OAK_WALL_SIGN),
            Map.entry(POPLAR_STANDING_SIGN, POPLAR_WALL_SIGN),
            Map.entry(SPRUCE_STANDING_SIGN, SPRUCE_WALL_SIGN),
            Map.entry(WARPED_STANDING_SIGN, WARPED_WALL_SIGN)
    );

    private static final List<BlockType> GLAZED_TERRACOTTA = List.of(
            BLACK_GLAZED_TERRACOTTA, BLUE_GLAZED_TERRACOTTA, BROWN_GLAZED_TERRACOTTA, CYAN_GLAZED_TERRACOTTA,
            GRAY_GLAZED_TERRACOTTA, GREEN_GLAZED_TERRACOTTA, LIGHT_BLUE_GLAZED_TERRACOTTA, LIGHT_GRAY_GLAZED_TERRACOTTA,
            LIME_GLAZED_TERRACOTTA, MAGENTA_GLAZED_TERRACOTTA, ORANGE_GLAZED_TERRACOTTA, PINK_GLAZED_TERRACOTTA,
            PURPLE_GLAZED_TERRACOTTA, RED_GLAZED_TERRACOTTA, WHITE_GLAZED_TERRACOTTA, YELLOW_GLAZED_TERRACOTTA
    );

    private static final List<BlockType> RENEWABLE_TALL_FLOWERS = List.of(
            LILAC, PEONY, ROSE_BUSH, SUNFLOWER
    );

    private static final List<BlockType> SINGLE_PLANTS = List.of(
            ALLIUM, AZURE_BLUET, BLUE_ORCHID, CLOSED_EYEBLOSSOM, CORNFLOWER, DANDELION,
            FERN, GOLDEN_DANDELION, LILY_OF_THE_VALLEY, OPEN_EYEBLOSSOM, ORANGE_TULIP,
            OXEYE_DAISY, PINK_TULIP, POPPY, RED_SHRUB, RED_TULIP, SHORT_GRASS,
            SWEET_BERRY_BUSH, TORCHFLOWER, WHITE_TULIP
    );

    public static void configure(CloudBlockRegistry registry) {
        BLOCK_VARIANTS.forEach(registry::registerVariants);
        VanillaNoteBlockInstruments.configure(registry);
        VanillaPushReactions.configure(registry);
        configureFenceGates(registry);
        configureFences(registry);
        configureBars(registry);
        configureClimbingBlocks(registry);
        configureMultifaceBlocks(registry);
        configureBuildingBlockSlabs(registry);
        configureAquaticBlocks(registry);
        configureBanners(registry);
        configureBeehives(registry);
        configureCopperGolemStatues(registry);
        configureLanterns(registry);
        configureSkulls(registry);
        configureStairs(registry);
        configureVegetation(registry);
        VanillaCrops.configure(registry);
        VanillaTreeGrowers.configure(registry);
        configureWalls(registry);

        configureWoodenButton(registry, ACACIA_BUTTON);
        configureDoor(registry, ACACIA_DOOR);
        configureHangingSign(registry, ACACIA_HANGING_SIGN);
        configureLeaves(registry, ACACIA_LEAVES, VanillaBlockLoot.leaves(ACACIA_LEAVES, ACACIA_SAPLING, false));
        configureSlab(registry, ACACIA_SLAB, ACACIA_DOUBLE_SLAB);
        configureTrapdoor(registry, ACACIA_TRAPDOOR);
        configurePoweredRail(registry, ACTIVATOR_RAIL);
        configureSlab(registry, ANDESITE_SLAB, ANDESITE_DOUBLE_SLAB);
        configureAnvil(registry, ANVIL);
        configureLeaves(registry, AZALEA_LEAVES, VanillaBlockLoot.leaves(AZALEA_LEAVES, AZALEA, false));
        configureLeaves(registry, AZALEA_LEAVES_FLOWERED,
                VanillaBlockLoot.leaves(AZALEA_LEAVES_FLOWERED, FLOWERING_AZALEA, false));
        configureWoodenButton(registry, BAMBOO_BUTTON);
        configureDoor(registry, BAMBOO_DOOR);
        configureHangingSign(registry, BAMBOO_HANGING_SIGN);
        configureSlab(registry, BAMBOO_MOSAIC_SLAB, BAMBOO_MOSAIC_DOUBLE_SLAB);
        configureSlab(registry, BAMBOO_SLAB, BAMBOO_DOUBLE_SLAB);
        configureTrapdoor(registry, BAMBOO_TRAPDOOR);
        configureUsable(registry, BARREL, ContainerBlockHandlers.BARREL);
        configureUsable(registry, BEACON, ContainerBlockHandlers.BEACON);
        configureBell(registry);
        configureBed(registry, BED);
        registry.configure(BED)
                .set(BlockComponents.BOUNCE_RESTITUTION, 0.75f)
                .set(BlockComponents.FALL_DISTANCE_REDUCTION, 0.5f);

        registry.configure(BIG_DRIPLEAF)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, BigDripleafBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, BigDripleafBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_STATE_CHANGED, BigDripleafBlockHandlers.ON_STATE_CHANGED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, BigDripleafBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_ENTITY_INSIDE, BigDripleafBlockHandlers.ON_ENTITY_INSIDE)
                .set(BlockComponents.ON_PROJECTILE_HIT, BigDripleafBlockHandlers.ON_PROJECTILE_HIT)
                .set(BlockComponents.ON_TICK, BigDripleafBlockHandlers.ON_TICK)
                .set(BlockComponents.FERTILIZE, BigDripleafBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, BigDripleafBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, BigDripleafBlockHandlers.GET_PICK_BLOCK);

        configureWoodenButton(registry, BIRCH_BUTTON);
        configureDoor(registry, BIRCH_DOOR);
        configureHangingSign(registry, BIRCH_HANGING_SIGN);
        configureLeaves(registry, BIRCH_LEAVES, VanillaBlockLoot.leaves(BIRCH_LEAVES, BIRCH_SAPLING, false));
        configureSlab(registry, BIRCH_SLAB, BIRCH_DOUBLE_SLAB);
        configureTrapdoor(registry, BIRCH_TRAPDOOR);
        configureConcretePowder(registry, BLACK_CONCRETE_POWDER, BLACK_CONCRETE);
        configureShulkerBox(registry, BLACK_SHULKER_BOX);
        configureSlab(registry, BLACKSTONE_SLAB, BLACKSTONE_DOUBLE_SLAB);
        configureFurnace(registry, BLAST_FURNACE, ContainerBlockHandlers.BLAST_FURNACE);
        configureConcretePowder(registry, BLUE_CONCRETE_POWDER, BLUE_CONCRETE);
        registry.configure(BLUE_ICE).set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(BLUE_ICE));
        configureShulkerBox(registry, BLUE_SHULKER_BOX);
        configureUsable(registry, BREWING_STAND, ContainerBlockHandlers.BREWING_STAND);
        registry.configure(BREWING_STAND).set(BlockComponents.GET_LOOT, BrewingStandBlockHandlers.GET_LOOT);
        configureSlab(registry, BRICK_SLAB, BRICK_DOUBLE_SLAB);
        registry.configure(BRITTLE_ICE)
                .set(BlockComponents.ON_STEP_ON, BrittleIceBlockHandlers.ON_STEP_ON)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(BRITTLE_ICE));
        configureConcretePowder(registry, BROWN_CONCRETE_POWDER, BROWN_CONCRETE);
        configureShulkerBox(registry, BROWN_SHULKER_BOX);

        registry.configure(BUBBLE_COLUMN)
                .set(BlockComponents.CAN_BE_REPLACED, (block, replacement, context) -> true)
                .set(BlockComponents.ON_STATE_CHANGED, BubbleColumnBlockHandlers::schedule)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        (block, _, _) -> BubbleColumnBlockHandlers.schedule(block))
                .set(BlockComponents.ON_TICK, (block, random) -> BubbleColumnBlockHandlers.update(block))
                .set(BlockComponents.ON_ENTITY_INSIDE, BubbleColumnBlockHandlers.ON_ENTITY_INSIDE);

        registry.configure(BUSH).set(BlockComponents.GET_LOOT, VanillaBlockLoot.shearsOrSilkTouchOnly(BUSH));
        registry.configure(CACTUS).set(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.CACTUS_ENTITY_INSIDE);
        configureUsable(registry, CAKE, CakeBlockHandlers.cake(CANDLE_CAKES));
        configureCakeSupport(registry, CAKE);
        CANDLE_CAKES.forEach((candle, cake) -> configureCandleCake(registry, cake, candle));
        configureSculkSensor(registry, CALIBRATED_SCULK_SENSOR,
                new SculkSensorHandlers(10, 16, true));
        configureCampfire(registry, CAMPFIRE);
        configureUsable(registry, CARTOGRAPHY_TABLE, ContainerBlockHandlers.CARTOGRAPHY_TABLE);
        for (BlockType type : List.of(CARVED_PUMPKIN, LIT_PUMPKIN)) {
            registry.configure(type).set(BlockComponents.ON_ADDED,
                    DefaultBlockHandlers.whenPlaced(CarvedPumpkinBlockHandlers.ON_PLACED));
        }

        registry.configure(CAULDRON)
                .set(BlockComponents.USE, CauldronBlockHandlers.USE)
                .set(BlockComponents.ON_STATE_CHANGED, CauldronBlockHandlers.ON_STATE_CHANGED)
                .set(BlockComponents.ON_TICK, CauldronBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_ENTITY_INSIDE, CauldronBlockHandlers.ON_ENTITY_INSIDE);

        configureWoodenButton(registry, CHERRY_BUTTON);
        configureDoor(registry, CHERRY_DOOR);
        configureHangingSign(registry, CHERRY_HANGING_SIGN);
        configureLeaves(registry, CHERRY_LEAVES, VanillaBlockLoot.leaves(CHERRY_LEAVES, CHERRY_SAPLING, false));
        configureSlab(registry, CHERRY_SLAB, CHERRY_DOUBLE_SLAB);
        configureTrapdoor(registry, CHERRY_TRAPDOOR);
        configureChests(registry);
        configureAnvil(registry, CHIPPED_ANVIL);

        registry.configure(CHORUS_FLOWER)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.CAN_SURVIVE, ChorusBlockHandlers.FLOWER_CAN_SURVIVE)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.CHORUS_FLOWER_BLOCK_SUPPORT_SHAPE)
                .set(BlockComponents.UPDATE_SHAPE, ChorusBlockHandlers.FLOWER_UPDATE_SHAPE)
                .set(BlockComponents.ON_PROJECTILE_HIT, ChorusBlockHandlers.FLOWER_PROJECTILE_HIT)
                .set(BlockComponents.ON_RANDOM_TICK, ChorusBlockHandlers.FLOWER_RANDOM_TICK)
                .set(BlockComponents.ON_TICK, ChorusBlockHandlers.ON_TICK);

        registry.configure(CHORUS_PLANT)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ChorusBlockHandlers.PLANT_PLACEMENT)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(ChorusBlockHandlers.PLANT_ADDED))
                .set(BlockComponents.CAN_SURVIVE, ChorusBlockHandlers.PLANT_CAN_SURVIVE)
                .set(BlockComponents.GET_LOOT, ChorusBlockHandlers.PLANT_LOOT)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, ChorusBlockHandlers.PLANT_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, ChorusBlockHandlers.ON_TICK);

        configureSlab(registry, CINNABAR_BRICK_SLAB, CINNABAR_BRICK_DOUBLE_SLAB);
        configureSlab(registry, CINNABAR_SLAB, CINNABAR_DOUBLE_SLAB);
        configureOre(registry, COAL_ORE, OreLoot.coal(COAL_ORE.getDefaultState()));
        configureSlab(registry, COBBLED_DEEPSLATE_SLAB, COBBLED_DEEPSLATE_DOUBLE_SLAB);
        configureSlab(registry, COBBLESTONE_SLAB, COBBLESTONE_DOUBLE_SLAB);
        configureTorch(registry, COLORED_TORCH_BLUE);
        configureTorch(registry, COLORED_TORCH_GREEN);
        configureTorch(registry, COLORED_TORCH_PURPLE);
        configureTorch(registry, COLORED_TORCH_RED);
        configureComparator(registry, POWERED_COMPARATOR);
        configureComparator(registry, UNPOWERED_COMPARATOR);
        registry.configure(CONDUIT).set(BlockComponents.ON_STATE_CHANGED, ConduitBlockHandlers.ON_STATE_CHANGED);
        configureDoor(registry, COPPER_DOOR);
        configureOre(registry, COPPER_ORE, OreLoot.copper(COPPER_ORE.getDefaultState()));
        configureTorch(registry, COPPER_TORCH);
        configureTrapdoor(registry, COPPER_TRAPDOOR);
        configureUsable(registry, COMPOSTER, ComposterBlockHandlers.USE);
        registry.configure(COMPOSTER)
                .set(BlockComponents.ON_TICK, ComposterBlockHandlers.ON_TICK)
                .set(ItemTransfer.CONTAINER, ComposterBlockHandlers.CONTAINER);
        configureUsable(registry, CRAFTER, ContainerBlockHandlers.CRAFTER);
        registry.configure(CRAFTER)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, CrafterBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_PLACE, CrafterBlockHandlers.ON_PLACE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, CrafterBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, CrafterBlockHandlers.CRAFT);
        configureUsable(registry, CRAFTING_TABLE, ContainerBlockHandlers.CRAFTING_TABLE);
        configureWoodenButton(registry, CRIMSON_BUTTON);
        configureDoor(registry, CRIMSON_DOOR);
        configureHangingSign(registry, CRIMSON_HANGING_SIGN);
        configureSlab(registry, CRIMSON_SLAB, CRIMSON_DOUBLE_SLAB);
        configureTrapdoor(registry, CRIMSON_TRAPDOOR);
        configureSlab(registry, CUT_COPPER_SLAB, DOUBLE_CUT_COPPER_SLAB);
        configureSlab(registry, CUT_RED_SANDSTONE_SLAB, CUT_RED_SANDSTONE_DOUBLE_SLAB);
        configureSlab(registry, CUT_SANDSTONE_SLAB, CUT_SANDSTONE_DOUBLE_SLAB);
        configureConcretePowder(registry, CYAN_CONCRETE_POWDER, CYAN_CONCRETE);
        configureShulkerBox(registry, CYAN_SHULKER_BOX);
        configureAnvil(registry, DAMAGED_ANVIL);
        configureWoodenButton(registry, DARK_OAK_BUTTON);
        configureDoor(registry, DARK_OAK_DOOR);
        configureHangingSign(registry, DARK_OAK_HANGING_SIGN);
        configureLeaves(registry, DARK_OAK_LEAVES, VanillaBlockLoot.leaves(DARK_OAK_LEAVES, DARK_OAK_SAPLING, true));
        configureSlab(registry, DARK_OAK_SLAB, DARK_OAK_DOUBLE_SLAB);
        configureTrapdoor(registry, DARK_OAK_TRAPDOOR);
        configureSlab(registry, DARK_PRISMARINE_SLAB, DARK_PRISMARINE_DOUBLE_SLAB);
        configureDaylightDetectors(registry);

        registry.configure(DEEPSLATE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchAlternative(DEEPSLATE, COBBLED_DEEPSLATE));

        configureSlab(registry, DEEPSLATE_BRICK_SLAB, DEEPSLATE_BRICK_DOUBLE_SLAB);
        configureOre(registry, DEEPSLATE_COAL_ORE, OreLoot.coal(DEEPSLATE_COAL_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_COPPER_ORE, OreLoot.copper(DEEPSLATE_COPPER_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_DIAMOND_ORE, OreLoot.diamond(DEEPSLATE_DIAMOND_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_EMERALD_ORE, OreLoot.emerald(DEEPSLATE_EMERALD_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_GOLD_ORE, OreLoot.gold(DEEPSLATE_GOLD_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_IRON_ORE, OreLoot.iron(DEEPSLATE_IRON_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_LAPIS_ORE, OreLoot.lapis(DEEPSLATE_LAPIS_ORE.getDefaultState()));
        configureOre(registry, DEEPSLATE_REDSTONE_ORE, OreLoot.redstone(DEEPSLATE_REDSTONE_ORE.getDefaultState()));
        configureSlab(registry, DEEPSLATE_TILE_SLAB, DEEPSLATE_TILE_DOUBLE_SLAB);
        configureDetectorRail(registry);
        configureOre(registry, DIAMOND_ORE, OreLoot.diamond(DIAMOND_ORE.getDefaultState()));
        configureSlab(registry, DIORITE_SLAB, DIORITE_DOUBLE_SLAB);
        configureUsable(registry, DISPENSER, ContainerBlockHandlers.DISPENSER);
        registry.configure(DISPENSER)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, DispenserBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, DispenserBlockHandlers.DISPENSE);
        configureFalling(registry, DRAGON_EGG, SoundTypes.LAND_STONE, SoundTypes.DIG_STONE)
                .set(BlockComponents.ATTACK, DragonEggBlockHandlers.ATTACK)
                .set(BlockComponents.USE, DragonEggBlockHandlers.USE);

        registry.configure(DRIED_GHAST)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(DriedGhastBlockHandlers.ON_ADDED))
                .set(BlockComponents.ON_LIQUID_CHANGED, DriedGhastBlockHandlers.ON_LIQUID_CHANGED)
                .set(BlockComponents.ON_RANDOM_TICK, DriedGhastBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.ON_TICK, DriedGhastBlockHandlers.ON_TICK);

        configureUsable(registry, DROPPER, ContainerBlockHandlers.DROPPER);
        registry.configure(DROPPER)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, DispenserBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, DispenserBlockHandlers.dispense(item -> VanillaDispenseBehaviors.DROPPER.behaviors()));
        configureOre(registry, EMERALD_ORE, OreLoot.emerald(EMERALD_ORE.getDefaultState()));
        configureUsable(registry, ENCHANTING_TABLE, ContainerBlockHandlers.ENCHANTING_TABLE);
        registry.configure(ENCHANTING_TABLE).set(BlockComponents.GET_LOOT, EnchantingTableBlockHandlers.GET_LOOT);

        registry.configure(END_GATEWAY)
                .set(BlockComponents.SPECTATOR_USE, SpectatorPortalHandlers.END_GATEWAY)
                .set(BlockComponents.GET_COLLISION_SHAPE, EndGatewayBlockHandlers.COLLISION_SHAPE)
                .set(BlockComponents.GET_ENTITY_INSIDE_COLLISION_SHAPE, EndGatewayBlockHandlers.ENTITY_INSIDE_SHAPE)
                .set(BlockComponents.ON_ENTITY_INSIDE, EndGatewayBlockHandlers.ON_ENTITY_INSIDE);

        registry.configure(END_PORTAL)
                .set(BlockComponents.SPECTATOR_USE, SpectatorPortalHandlers.END)
                .set(BlockComponents.GET_COLLISION_SHAPE, EndPortalBlockHandlers.COLLISION_SHAPE)
                .set(BlockComponents.GET_ENTITY_INSIDE_COLLISION_SHAPE, EndPortalBlockHandlers.ENTITY_INSIDE_SHAPE)
                .set(BlockComponents.ON_ENTITY_INSIDE, EndPortalBlockHandlers.ON_ENTITY_INSIDE);

        registry.configure(END_PORTAL_FRAME)
                .set(BlockComponents.ON_DESTROY, EndPortalBlockHandlers.DESTROY_FRAME);

        configureSlab(registry, END_STONE_BRICK_SLAB, END_STONE_BRICK_DOUBLE_SLAB);
        registry.configure(END_ROD)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, EndRodBlockHandlers.RESOLVE_PLACEMENT_STATE);
        configureDoor(registry, EXPOSED_COPPER_DOOR);
        configureTrapdoor(registry, EXPOSED_COPPER_TRAPDOOR);
        configureSlab(registry, EXPOSED_CUT_COPPER_SLAB, EXPOSED_DOUBLE_CUT_COPPER_SLAB);
        registry.configure(FARMLAND)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, FarmlandBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, FarmlandBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, FarmlandBlockHandlers.ON_TICK)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, FarmlandBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.ON_FALL_ON, FarmlandBlockHandlers.FALL_ON);

        registry.configure(FIRE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, FireBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(FireBlockHandlers.ON_ADDED))
                .set(BlockComponents.CAN_SURVIVE, FireBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, FireBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.FIRE_ENTITY_INSIDE);

        configureLiquid(registry, FLOWING_LAVA, LiquidTypes.FLOWING_LAVA)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, LiquidBlockHandlers::randomTick)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> LiquidBlockHandlers.schedule(block))
                .set(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.LAVA_ENTITY_INSIDE);
        configureLiquid(registry, FLOWING_WATER, LiquidTypes.FLOWING_WATER)
                .set(BlockComponents.ON_STATE_CHANGED, BubbleColumnBlockHandlers::scheduleFormation)
                .set(BlockComponents.ON_TICK, (block, random) -> BubbleColumnBlockHandlers.update(block))
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> {
                    LiquidBlockHandlers.schedule(block);
                    BubbleColumnBlockHandlers.scheduleFormation(block);
                });
        configureItemFrame(registry, FRAME);

        registry.configure(FLOWER_POT)
                .set(BlockComponents.USE, FlowerPotBlockHandlers.USE)
                .set(BlockComponents.CAN_SURVIVE, FlowerPotBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, FlowerPotBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.GET_LOOT, FlowerPotBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, FlowerPotBlockHandlers.GET_PICK_BLOCK);

        registry.configure(FROSTED_ICE)
                .set(BlockComponents.AFTER_BREAK, IceBlockHandlers.AFTER_BREAK)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(FrostedIceBlockHandlers.ON_ADDED))
                .set(BlockComponents.ON_TICK, FrostedIceBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_REMOVE, FrostedIceBlockHandlers.ON_REMOVE)
                .set(BlockComponents.GET_PICK_BLOCK, FrostedIceBlockHandlers.GET_PICK_BLOCK);

        configureFurnace(registry, FURNACE, ContainerBlockHandlers.FURNACE);
        registry.configure(GLASS).set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(GLASS));
        configureItemFrame(registry, GLOW_FRAME);

        registry.configure(GLOWSTONE)
                .set(BlockComponents.GET_LOOT,
                        VanillaBlockLoot.silkTouchWithUniformBonus(GLOWSTONE, ItemTypes.GLOWSTONE_DUST, 2, 4, 4));

        configureOre(registry, GOLD_ORE, OreLoot.gold(GOLD_ORE.getDefaultState()));
        configurePoweredRail(registry, GOLDEN_RAIL);
        configureSlab(registry, GRANITE_SLAB, GRANITE_DOUBLE_SLAB);

        registry.configure(GRASS_BLOCK)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchAlternative(GRASS_BLOCK, DIRT));

        registry.configure(GRASS_PATH)
                .set(BlockComponents.GET_LOOT, (block, context) -> List.of(ItemStack.from(DIRT.getDefaultState())));

        configureFalling(registry, GRAVEL, SoundTypes.LAND_GRAVEL, SoundTypes.DIG_GRAVEL);
        configureConcretePowder(registry, GRAY_CONCRETE_POWDER, GRAY_CONCRETE);
        configureShulkerBox(registry, GRAY_SHULKER_BOX);
        configureConcretePowder(registry, GREEN_CONCRETE_POWDER, GREEN_CONCRETE);
        configureShulkerBox(registry, GREEN_SHULKER_BOX);
        configureUsable(registry, GRINDSTONE, ContainerBlockHandlers.GRINDSTONE);
        registry.configure(GRINDSTONE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, GrindstoneBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, GrindstoneBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(GrindstoneBlockHandlers.CAN_SURVIVE))
                .set(BlockComponents.ON_LIQUID_CHANGED, GrindstoneBlockHandlers.ON_LIQUID_CHANGED);
        configureUsable(registry, HOPPER, ContainerBlockHandlers.HOPPER);
        registry.configure(HOPPER)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, HopperBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(HopperBlockHandlers.ON_PLACED))
                .set(BlockComponents.ON_ENTITY_INSIDE, HopperBlockHandlers.ON_ENTITY_INSIDE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, HopperBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.SUPPORTS_REDSTONE_WIRE, true);

        registry.configure(ICE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(ICE))
                .set(BlockComponents.AFTER_BREAK, IceBlockHandlers.AFTER_BREAK)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, IceBlockHandlers.ON_RANDOM_TICK);

        registry.configure(ICE_CRYSTAL)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, IceCrystalBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, IceCrystalBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, IceCrystalBlockHandlers.UPDATE_SHAPE);

        configureSpeleothem(registry, ICICLE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, IcicleBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, IcicleBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.ON_FALL_ON, SpeleothemBlockHandlers.ON_FALL_ON);

        Map.of(
                STONE, INFESTED_STONE,
                COBBLESTONE, INFESTED_COBBLESTONE,
                STONE_BRICKS, INFESTED_STONE_BRICKS,
                MOSSY_STONE_BRICKS, INFESTED_MOSSY_STONE_BRICKS,
                CRACKED_STONE_BRICKS, INFESTED_CRACKED_STONE_BRICKS,
                CHISELED_STONE_BRICKS, INFESTED_CHISELED_STONE_BRICKS,
                DEEPSLATE, INFESTED_DEEPSLATE
        ).forEach((host, infested) -> {
            registry.configure(host).set(BlockComponents.INFESTED_VARIANT, infested);
            registry.configure(infested)
                    .set(BlockComponents.INFESTATION_HOST, host)
                    .set(BlockComponents.GET_LOOT, InfestedBlockHandlers.GET_LOOT)
                    .set(BlockComponents.AFTER_BREAK, InfestedBlockHandlers.AFTER_BREAK)
                    .set(BlockComponents.ON_EXPLOSION_HIT, InfestedBlockHandlers.ON_EXPLOSION_HIT);
        });

        configureDoor(registry, IRON_DOOR);
        configureOre(registry, IRON_ORE, OreLoot.iron(IRON_ORE.getDefaultState()));
        configureTrapdoor(registry, IRON_TRAPDOOR);

        configureUsable(registry, JUKEBOX, JukeboxBlockHandlers.USE);
        configureUsable(registry, CHISELED_BOOKSHELF, ChiseledBookshelfBlockHandlers.USE);
        configureUsable(registry, DECORATED_POT, DecoratedPotBlockHandlers.USE);
        registry.configure(DECORATED_POT)
                .set(BlockComponents.GET_LOOT, DecoratedPotBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, DecoratedPotBlockHandlers.GET_PICK_BLOCK)
                .set(BlockComponents.ON_PROJECTILE_HIT, DecoratedPotBlockHandlers.ON_PROJECTILE_HIT);
        registry.configure(JUKEBOX).set(BlockComponents.GET_REDSTONE_SIGNAL, JukeboxBlockHandlers.GET_REDSTONE_SIGNAL);

        configureWoodenButton(registry, JUNGLE_BUTTON);
        configureDoor(registry, JUNGLE_DOOR);
        configureHangingSign(registry, JUNGLE_HANGING_SIGN);
        configureLeaves(registry, JUNGLE_LEAVES, VanillaBlockLoot.jungleLeaves(JUNGLE_LEAVES, JUNGLE_SAPLING));
        configureSlab(registry, JUNGLE_SLAB, JUNGLE_DOUBLE_SLAB);
        configureTrapdoor(registry, JUNGLE_TRAPDOOR);
        configureOre(registry, LAPIS_ORE, OreLoot.lapis(LAPIS_ORE.getDefaultState()));
        configureLiquid(registry, LAVA, LiquidTypes.LAVA)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, LiquidBlockHandlers::randomTick)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> LiquidBlockHandlers.schedule(block))
                .set(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.LAVA_ENTITY_INSIDE);
        registry.configure(LECTERN)
                .set(BlockComponents.USE, LecternBlockHandlers.USE)
                .set(BlockComponents.ATTACK, LecternBlockHandlers.ATTACK)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, LecternBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, LecternBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL)
                .set(BlockComponents.IS_SIGNAL_SOURCE, LecternBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.ON_REMOVE, LecternBlockHandlers.ON_REMOVE)
                .set(BlockComponents.ON_TICK, LecternBlockHandlers.ON_TICK);

        registry.configure(LEVER)
                .set(BlockComponents.CAN_SURVIVE, LeverBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, LeverBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, LeverBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, LeverBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL)
                .set(BlockComponents.USE, LeverBlockHandlers.USE)
                .set(BlockComponents.ON_EXPLOSION_HIT, LeverBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.UPDATE_SHAPE, LeverBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_REMOVE, LeverBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, LeverBlockHandlers.IS_SIGNAL_SOURCE);

        configureConcretePowder(registry, LIGHT_BLUE_CONCRETE_POWDER, LIGHT_BLUE_CONCRETE);
        configureShulkerBox(registry, LIGHT_BLUE_SHULKER_BOX);
        configureConcretePowder(registry, LIGHT_GRAY_CONCRETE_POWDER, LIGHT_GRAY_CONCRETE);
        configureShulkerBox(registry, LIGHT_GRAY_SHULKER_BOX);
        configureConcretePowder(registry, LIME_CONCRETE_POWDER, LIME_CONCRETE);
        configureShulkerBox(registry, LIME_SHULKER_BOX);
        configureFurnace(registry, LIT_BLAST_FURNACE, ContainerBlockHandlers.BLAST_FURNACE);
        configureOre(registry, LIT_DEEPSLATE_REDSTONE_ORE, OreLoot.redstone(DEEPSLATE_REDSTONE_ORE.getDefaultState()));
        configureFurnace(registry, LIT_FURNACE, ContainerBlockHandlers.FURNACE);
        configureOre(registry, LIT_REDSTONE_ORE, OreLoot.redstone(REDSTONE_ORE.getDefaultState()));
        configureFurnace(registry, LIT_SMOKER, ContainerBlockHandlers.SMOKER);
        configureUsable(registry, LOOM, ContainerBlockHandlers.LOOM);
        configureConcretePowder(registry, MAGENTA_CONCRETE_POWDER, MAGENTA_CONCRETE);
        configureShulkerBox(registry, MAGENTA_SHULKER_BOX);
        configureWoodenButton(registry, MANGROVE_BUTTON);
        configureDoor(registry, MANGROVE_DOOR);
        configureHangingSign(registry, MANGROVE_HANGING_SIGN);
        configureLeaves(registry, MANGROVE_LEAVES, VanillaBlockLoot.mangroveLeaves(MANGROVE_LEAVES));
        registry.configure(MANGROVE_LEAVES).set(BlockComponents.FERTILIZE, MangrovePropaguleBlockHandlers.FERTILIZE_LEAVES);

        registry.configure(MANGROVE_PROPAGULE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, MangrovePropaguleBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, MangrovePropaguleBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, MangrovePropaguleBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, MangrovePropaguleBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.FERTILIZE, MangrovePropaguleBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, MangrovePropaguleBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, MangrovePropaguleBlockHandlers.GET_PICK_BLOCK);

        configureSlab(registry, MANGROVE_SLAB, MANGROVE_DOUBLE_SLAB);
        configureTrapdoor(registry, MANGROVE_TRAPDOOR);
        configureSlab(registry, MOSSY_COBBLESTONE_SLAB, MOSSY_COBBLESTONE_DOUBLE_SLAB);
        configureSlab(registry, MOSSY_STONE_BRICK_SLAB, MOSSY_STONE_BRICK_DOUBLE_SLAB);

        registry.configure(MUD)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.FULL_BLOCK_SUPPORT_SHAPE);

        configureSlab(registry, MUD_BRICK_SLAB, MUD_BRICK_DOUBLE_SLAB);

        registry.configure(MYCELIUM)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchAlternative(MYCELIUM, DIRT));

        configureSlab(registry, NETHER_BRICK_SLAB, NETHER_BRICK_DOUBLE_SLAB);
        configureOre(registry, NETHER_GOLD_ORE, OreLoot.netherGold(NETHER_GOLD_ORE.getDefaultState()));

        configureUsable(registry, NOTE_BLOCK, NoteBlockHandlers.USE);
        registry.configure(NOTE_BLOCK)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(NoteBlockHandlers.ON_PLACED))
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, NoteBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_START_MINING, NoteBlockHandlers.ON_START_MINING);

        configureWoodenButton(registry, OAK_BUTTON);

        registry.configure(OBSERVER)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ObserverBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.UPDATE_SHAPE, ObserverBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_TICK, ObserverBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(ObserverBlockHandlers.ON_PLACED))
                .set(BlockComponents.ON_REMOVE, ObserverBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, ObserverBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, ObserverBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, ObserverBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.CONNECTS_TO_REDSTONE_WIRE, ObserverBlockHandlers.CONNECTS_TO_REDSTONE_WIRE);
        configureDoor(registry, OAK_DOOR);
        configureHangingSign(registry, OAK_HANGING_SIGN);
        configureLeaves(registry, OAK_LEAVES, VanillaBlockLoot.leaves(OAK_LEAVES, OAK_SAPLING, true));
        configureSlab(registry, OAK_SLAB, OAK_DOUBLE_SLAB);
        configureTrapdoor(registry, OAK_TRAPDOOR);
        configureConcretePowder(registry, ORANGE_CONCRETE_POWDER, ORANGE_CONCRETE);
        configureLeaves(registry, ORANGE_POPLAR_LEAVES, VanillaBlockLoot.leaves(ORANGE_POPLAR_LEAVES, POPLAR_SAPLING, false));
        configureShulkerBox(registry, ORANGE_SHULKER_BOX);
        configureDoor(registry, OXIDIZED_COPPER_DOOR);
        configureTrapdoor(registry, OXIDIZED_COPPER_TRAPDOOR);
        configureSlab(registry, OXIDIZED_CUT_COPPER_SLAB, OXIDIZED_DOUBLE_CUT_COPPER_SLAB);
        configureWoodenButton(registry, PALE_OAK_BUTTON);
        configureDoor(registry, PALE_OAK_DOOR);
        configureHangingSign(registry, PALE_OAK_HANGING_SIGN);
        configureLeaves(registry, PALE_OAK_LEAVES, VanillaBlockLoot.leaves(PALE_OAK_LEAVES, PALE_OAK_SAPLING, false));
        configureSlab(registry, PALE_OAK_SLAB, PALE_OAK_DOUBLE_SLAB);
        configureTrapdoor(registry, PALE_OAK_TRAPDOOR);
        configureSlab(registry, PETRIFIED_OAK_SLAB, PETRIFIED_OAK_DOUBLE_SLAB);
        configureConcretePowder(registry, PINK_CONCRETE_POWDER, PINK_CONCRETE);
        configureShulkerBox(registry, PINK_SHULKER_BOX);
        registry.configure(PODZOL).set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchAlternative(PODZOL, DIRT));
        configureSpeleothem(registry, POINTED_DRIPSTONE)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, PointedDripstoneBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.ON_FALL_ON, SpeleothemBlockHandlers.ON_FALL_ON);
        configureSlab(registry, POLISHED_ANDESITE_SLAB, POLISHED_ANDESITE_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_BLACKSTONE_BRICK_SLAB, POLISHED_BLACKSTONE_BRICK_DOUBLE_SLAB);
        configureStoneButton(registry, POLISHED_BLACKSTONE_BUTTON);
        configureSlab(registry, POLISHED_BLACKSTONE_SLAB, POLISHED_BLACKSTONE_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_CINNABAR_SLAB, POLISHED_CINNABAR_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_DEEPSLATE_SLAB, POLISHED_DEEPSLATE_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_DIORITE_SLAB, POLISHED_DIORITE_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_GRANITE_SLAB, POLISHED_GRANITE_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_SULFUR_SLAB, POLISHED_SULFUR_DOUBLE_SLAB);
        configureSlab(registry, POLISHED_TUFF_SLAB, POLISHED_TUFF_DOUBLE_SLAB);
        configureWoodenButton(registry, POPLAR_BUTTON);
        registry.configure(PACKED_ICE).set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(PACKED_ICE));
        configureDoor(registry, POPLAR_DOOR);
        configureHangingSign(registry, POPLAR_HANGING_SIGN);
        configureSlab(registry, POPLAR_SLAB, POPLAR_DOUBLE_SLAB);
        configureTrapdoor(registry, POPLAR_TRAPDOOR);

        registry.configure(PORTAL)
                .set(BlockComponents.SPECTATOR_USE, SpectatorPortalHandlers.NETHER)
                .set(BlockComponents.UPDATE_SHAPE, PortalBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, PortalBlockHandlers.ON_RANDOM_TICK);

        registry.configure(POWDER_SNOW)
                .set(BlockComponents.BUCKET_PICKUP, PowderSnowBlockHandlers.BUCKET_PICKUP)
                .set(BlockComponents.GET_COLLISION_SHAPE, PowderSnowBlockHandlers.COLLISION_SHAPE)
                .set(BlockComponents.ON_FALL_ON, PowderSnowBlockHandlers.FALL_ON)
                .set(BlockComponents.ON_ENTITY_INSIDE, PowderSnowBlockHandlers.ENTITY_INSIDE);

        configureSlab(registry, PRISMARINE_BRICK_SLAB, PRISMARINE_BRICK_DOUBLE_SLAB);
        configureSlab(registry, PRISMARINE_SLAB, PRISMARINE_DOUBLE_SLAB);
        configureConcretePowder(registry, PURPLE_CONCRETE_POWDER, PURPLE_CONCRETE);
        configureShulkerBox(registry, PURPLE_SHULKER_BOX);
        configureSlab(registry, PURPUR_SLAB, PURPUR_DOUBLE_SLAB);
        configureOre(registry, QUARTZ_ORE, OreLoot.quartz(QUARTZ_ORE.getDefaultState()));
        configureSlab(registry, QUARTZ_SLAB, QUARTZ_DOUBLE_SLAB);

        configureRail(registry, RAIL)
                .set(BlockComponents.ON_ADDED, RailBlockHandlers.ON_ADDED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, RailBlockHandlers.ON_NEIGHBOUR_CHANGED);

        configureConcretePowder(registry, RED_CONCRETE_POWDER, RED_CONCRETE);
        configureSlab(registry, RED_NETHER_BRICK_SLAB, RED_NETHER_BRICK_DOUBLE_SLAB);
        configureLeaves(registry, RED_POPLAR_LEAVES, VanillaBlockLoot.leaves(RED_POPLAR_LEAVES, POPLAR_SAPLING, false));
        configureFalling(registry, RED_SAND, SoundTypes.LAND_SAND, SoundTypes.DIG_SAND);
        configureSlab(registry, RED_SANDSTONE_SLAB, RED_SANDSTONE_DOUBLE_SLAB);
        configureShulkerBox(registry, RED_SHULKER_BOX);

        registry.configure(REDSTONE_WIRE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, RedstoneWireBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, RedstoneWireBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.USE, RedstoneWireBlockHandlers.USE)
                .set(BlockComponents.UPDATE_SHAPE, RedstoneWireBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.UPDATE_INDIRECT_NEIGHBOUR_SHAPES, RedstoneWireBlockHandlers.UPDATE_INDIRECT_NEIGHBOUR_SHAPES)
                .set(BlockComponents.GET_CONTROL_INPUT_SIGNAL, RedstoneWireBlockHandlers.GET_CONTROL_INPUT_SIGNAL)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(RedstoneWireBlockHandlers.ON_PLACED))
                .set(BlockComponents.ON_REMOVE, RedstoneWireBlockHandlers.ON_REMOVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, RedstoneWireBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.IS_SIGNAL_SOURCE, RedstoneWireBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, RedstoneWireBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, RedstoneWireBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL)
                .set(BlockComponents.CONNECTS_TO_REDSTONE_WIRE, RedstoneWireBlockHandlers.CONNECTS_TO_REDSTONE_WIRE);

        configureOre(registry, REDSTONE_ORE, OreLoot.redstone(REDSTONE_ORE.getDefaultState()));
        configureRedstoneTorch(registry, REDSTONE_TORCH);

        registry.configure(REDSTONE_BLOCK)
                .set(BlockComponents.IS_SIGNAL_SOURCE, state -> true)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, (block, direction) -> SignalGetter.MAX_SIGNAL)
                .set(BlockComponents.GET_CONTROL_INPUT_SIGNAL, (block, direction) -> SignalGetter.MAX_SIGNAL);

        configureRedstoneLamp(registry, REDSTONE_LAMP);
        configureRedstoneLamp(registry, LIT_REDSTONE_LAMP);
        configureRepeater(registry, POWERED_REPEATER);
        configureRepeater(registry, UNPOWERED_REPEATER);
        configureSlab(registry, RESIN_BRICK_SLAB, RESIN_BRICK_DOUBLE_SLAB);
        configureUsable(registry, RESPAWN_ANCHOR, RespawnAnchorBlockHandlers.RESPAWN_ANCHOR);
        configureFalling(registry, SAND, SoundTypes.LAND_SAND, SoundTypes.DIG_SAND);
        configureSlab(registry, SANDSTONE_SLAB, SANDSTONE_DOUBLE_SLAB);
        configureSculkSensor(registry, SCULK_SENSOR, new SculkSensorHandlers(30, 8, false));

        registry.configure(SEA_LANTERN)
                .set(BlockComponents.GET_LOOT,
                        VanillaBlockLoot.silkTouchWithUniformBonus(SEA_LANTERN, ItemTypes.PRISMARINE_CRYSTALS, 2, 3, 5));

        registry.configure(SEA_PICKLE)
                .set(BlockComponents.CAN_BE_REPLACED, SeaPickleBlockHandlers.CAN_BE_REPLACED)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, SeaPickleBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, SeaPickleBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(SeaPickleBlockHandlers.CAN_SURVIVE))
                .set(BlockComponents.FERTILIZE, SeaPickleBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, SeaPickleBlockHandlers.GET_LOOT);

        configureUsable(registry, SMITHING_TABLE, ContainerBlockHandlers.SMITHING_TABLE);
        configureFurnace(registry, SMOKER, ContainerBlockHandlers.SMOKER);
        configureSlab(registry, SMOOTH_QUARTZ_SLAB, SMOOTH_QUARTZ_DOUBLE_SLAB);
        configureSlab(registry, SMOOTH_RED_SANDSTONE_SLAB, SMOOTH_RED_SANDSTONE_DOUBLE_SLAB);
        configureSlab(registry, SMOOTH_SANDSTONE_SLAB, SMOOTH_SANDSTONE_DOUBLE_SLAB);
        configureSlab(registry, SMOOTH_STONE_SLAB, SMOOTH_STONE_DOUBLE_SLAB);

        registry.configure(SNOW)
                .set(BlockComponents.GET_LOOT,
                        (block, context) -> List.of(ItemStack.from(ItemTypes.SNOWBALL).withCount(4)));

        configureFalling(registry, SNOW_LAYER, SoundTypes.LAND_SNOW, SoundTypes.DIG_SNOW)
                .set(BlockComponents.CAN_BE_REPLACED, SnowLayerBlockHandlers.CAN_BE_REPLACED)
                .set(BlockComponents.CAN_BE_REPLACED_BY_FALLING_BLOCK,
                        SnowLayerBlockHandlers.CAN_BE_REPLACED_BY_FALLING_BLOCK)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.CAN_SURVIVE, SnowLayerBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.SNOW_LAYER_BLOCK_SUPPORT_SHAPE)
                .set(BlockComponents.GET_FALLING_BREAK_DROP, SnowLayerBlockHandlers.FALLING_BREAK_DROP)
                .set(BlockComponents.GET_LOOT, SnowLayerBlockHandlers.GET_LOOT)
                .set(BlockComponents.IS_FREE_TO_FALL, SnowLayerBlockHandlers.IS_FREE_TO_FALL)
                .set(BlockComponents.UPDATE_SHAPE, SnowLayerBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.RESOLVE_FALLING_PLACEMENT, SnowLayerBlockHandlers.RESOLVE_FALLING_PLACEMENT)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, SnowLayerBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_RANDOM_TICK, SnowLayerBlockHandlers.ON_RANDOM_TICK);
        configureCampfire(registry, SOUL_CAMPFIRE);

        registry.configure(SOUL_FIRE)
                .set(BlockComponents.CAN_SURVIVE, FireBlockHandlers.SOUL_CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, FireBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.FIRE_ENTITY_INSIDE);

        registry.configure(SOUL_SAND)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.FULL_BLOCK_SUPPORT_SHAPE);

        configureTorch(registry, SOUL_TORCH);

        registry.configure(SPONGE)
                .set(BlockComponents.ON_STATE_CHANGED, SpongeBlockHandlers::absorb)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> SpongeBlockHandlers.absorb(block));

        registry.configure(SLIME)
                .set(BlockComponents.BOUNCE_RESTITUTION, 1f)
                .set(BlockComponents.ON_FALL_ON, SlimeBlockHandlers.ON_FALL_ON);

        registry.configure(SMALL_DRIPLEAF_BLOCK)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, SmallDripleafBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_BE_PLACED, SmallDripleafBlockHandlers.CAN_BE_PLACED)
                .set(BlockComponents.CAN_SURVIVE, SmallDripleafBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_STATE_CHANGED, SmallDripleafBlockHandlers.ON_STATE_CHANGED)
                .set(BlockComponents.ON_PLACE, SmallDripleafBlockHandlers.ON_PLACE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, SmallDripleafBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, SmallDripleafBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_DESTROY, SmallDripleafBlockHandlers.ON_DESTROY)
                .set(BlockComponents.FERTILIZE, SmallDripleafBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.shearsOnly(SMALL_DRIPLEAF_BLOCK));

        configureWoodenButton(registry, SPRUCE_BUTTON);
        configureDoor(registry, SPRUCE_DOOR);
        configureHangingSign(registry, SPRUCE_HANGING_SIGN);
        configureLeaves(registry, SPRUCE_LEAVES, VanillaBlockLoot.leaves(SPRUCE_LEAVES, SPRUCE_SAPLING, false));
        configureSlab(registry, SPRUCE_SLAB, SPRUCE_DOUBLE_SLAB);
        configureTrapdoor(registry, SPRUCE_TRAPDOOR);

        registry.configure(STONE)
                .set(BlockComponents.GET_LOOT,
                        (block, context) -> List.of(ItemStack.from(
                                context.enchantmentLevel(EnchantmentTypes.SILK_TOUCH) > 0
                                        ? BlockTypes.STONE.getDefaultState()
                                        : BlockTypes.COBBLESTONE.getDefaultState())));

        configureSlab(registry, STONE_BRICK_SLAB, STONE_BRICK_DOUBLE_SLAB);
        configureStoneButton(registry, STONE_BUTTON);
        configureSlab(registry, STONE_SLAB, STONE_DOUBLE_SLAB);
        configureUsable(registry, STONECUTTER_BLOCK, ContainerBlockHandlers.STONECUTTER);
        configureBed(registry, STRAW_BED);
        registry.configure(STRAW_BED).set(BlockComponents.BED_PROPERTIES, VanillaBedProperties.SINGLE_USE);
        configureSlab(registry, SULFUR_BRICK_SLAB, SULFUR_BRICK_DOUBLE_SLAB);
        configureSlab(registry, SULFUR_SLAB, SULFUR_DOUBLE_SLAB);
        configureSpeleothem(registry, SULFUR_SPIKE)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, SpeleothemBlockHandlers.naturalGrowth(SULFUR, 2));

        registry.configure(SWEET_BERRY_BUSH)
                .set(BlockComponents.ON_ENTITY_INSIDE, VegetationBlockHandlers.SWEET_BERRY_BUSH_ENTITY_INSIDE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.sweetBerryBush())
                .set(BlockComponents.USE, VegetationBlockHandlers.SWEET_BERRY_BUSH_USE);

        BlockTypes.values().stream()
                .filter(type -> type.getTraits().contains(BlockTraits.EXPLODE))
                .forEach(type -> registry.configure(type)
                        .set(BlockComponents.USE, TntBlockHandlers.USE)
                        .set(BlockComponents.GET_EXPLOSION_LOOT, DefaultBlockHandlers.NO_LOOT)
                        .set(BlockComponents.ON_EXPLOSION_HIT, TntBlockHandlers.ON_EXPLOSION_HIT)
                        .set(BlockComponents.ON_PROJECTILE_HIT, TntBlockHandlers.ON_PROJECTILE_HIT)
                        .set(BlockComponents.ON_DESTROY, TntBlockHandlers.ON_DESTROY)
                        .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(TntBlockHandlers.ON_PLACED))
                        .set(BlockComponents.ON_NEIGHBOUR_CHANGED, TntBlockHandlers.ON_NEIGHBOUR_CHANGED));
        configureTorch(registry, TORCH);

        registry.configure(TRIP_WIRE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, TripwireBlockHandlers.resolvePlacementState(TRIPWIRE))
                .set(BlockComponents.UPDATE_SHAPE, TripwireBlockHandlers.updateShape(TRIPWIRE))
                .set(BlockComponents.GET_LOOT, TripwireBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, TripwireBlockHandlers.GET_PICK_BLOCK)
                .set(BlockComponents.ON_ENTITY_INSIDE, TripwireBlockHandlers.entityInside(TRIPWIRE))
                .set(BlockComponents.GET_ENTITY_INSIDE_COLLISION_SHAPE, (state, context) -> state.getOutlineShape())
                .set(BlockComponents.ON_TICK, TripwireBlockHandlers.tick(TRIPWIRE))
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(TripwireBlockHandlers.placed(TRIPWIRE)))
                .set(BlockComponents.ON_REMOVE, TripwireBlockHandlers.remove(TRIPWIRE))
                .set(BlockComponents.ON_DESTROY, TripwireBlockHandlers.ON_DESTROY);

        registry.configure(TRIPWIRE_HOOK)
                .set(BlockComponents.CAN_SURVIVE, TripwireHookBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, TripwireHookBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, TripwireHookBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_PLACE, TripwireHookBlockHandlers.place(TRIPWIRE))
                .set(BlockComponents.ON_TICK, TripwireHookBlockHandlers.tick(TRIPWIRE))
                .set(BlockComponents.ON_REMOVE, TripwireHookBlockHandlers.remove(TRIPWIRE))
                .set(BlockComponents.IS_SIGNAL_SOURCE, TripwireHookBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, TripwireHookBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, TripwireHookBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL);

        configureSlab(registry, TUFF_BRICK_SLAB, TUFF_BRICK_DOUBLE_SLAB);
        configureSlab(registry, TUFF_SLAB, TUFF_DOUBLE_SLAB);

        registry.configure(TURTLE_EGG)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(TurtleEggBlockHandlers.ON_ADDED))
                .set(BlockComponents.CAN_BE_REPLACED, TurtleEggBlockHandlers.CAN_BE_REPLACED)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, TurtleEggBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_PLACE, TurtleEggBlockHandlers.ON_PLACE)
                .set(BlockComponents.ON_DESTROY, TurtleEggBlockHandlers.ON_DESTROY)
                .set(BlockComponents.ON_STEP_ON, TurtleEggBlockHandlers.ON_STEP_ON)
                .set(BlockComponents.ON_FALL_ON, TurtleEggBlockHandlers.ON_FALL_ON)
                .set(BlockComponents.ON_RANDOM_TICK, TurtleEggBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(TURTLE_EGG));

        configureTorch(registry, UNDERWATER_TORCH);
        configureShulkerBox(registry, UNDYED_SHULKER_BOX);
        configureRedstoneTorch(registry, UNLIT_REDSTONE_TORCH);
        configureWoodenButton(registry, WARPED_BUTTON);
        configureDoor(registry, WARPED_DOOR);
        configureHangingSign(registry, WARPED_HANGING_SIGN);
        configureSlab(registry, WARPED_SLAB, WARPED_DOUBLE_SLAB);
        configureTrapdoor(registry, WARPED_TRAPDOOR);
        configureLiquid(registry, WATER, LiquidTypes.WATER)
                .set(BlockComponents.ON_STATE_CHANGED, BubbleColumnBlockHandlers::scheduleFormation)
                .set(BlockComponents.ON_TICK, (block, random) -> BubbleColumnBlockHandlers.update(block))
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> {
                    LiquidBlockHandlers.schedule(block);
                    BubbleColumnBlockHandlers.scheduleFormation(block);
                });

        registry.configure(WATERLILY)
                .set(BlockComponents.CAN_SURVIVE, LilyPadBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(LilyPadBlockHandlers.CAN_SURVIVE))
                .set(BlockComponents.ON_ENTITY_INSIDE, LilyPadBlockHandlers.ON_ENTITY_INSIDE);

        configureDoor(registry, WAXED_COPPER_DOOR);
        configureTrapdoor(registry, WAXED_COPPER_TRAPDOOR);
        configureSlab(registry, WAXED_CUT_COPPER_SLAB, WAXED_DOUBLE_CUT_COPPER_SLAB);
        configureDoor(registry, WAXED_EXPOSED_COPPER_DOOR);
        configureTrapdoor(registry, WAXED_EXPOSED_COPPER_TRAPDOOR);
        configureSlab(registry, WAXED_EXPOSED_CUT_COPPER_SLAB, WAXED_EXPOSED_DOUBLE_CUT_COPPER_SLAB);
        configureDoor(registry, WAXED_OXIDIZED_COPPER_DOOR);
        configureTrapdoor(registry, WAXED_OXIDIZED_COPPER_TRAPDOOR);
        configureSlab(registry, WAXED_OXIDIZED_CUT_COPPER_SLAB, WAXED_OXIDIZED_DOUBLE_CUT_COPPER_SLAB);
        configureDoor(registry, WAXED_WEATHERED_COPPER_DOOR);
        configureTrapdoor(registry, WAXED_WEATHERED_COPPER_TRAPDOOR);
        configureSlab(registry, WAXED_WEATHERED_CUT_COPPER_SLAB, WAXED_WEATHERED_DOUBLE_CUT_COPPER_SLAB);
        configureDoor(registry, WEATHERED_COPPER_DOOR);
        configureTrapdoor(registry, WEATHERED_COPPER_TRAPDOOR);
        configureSlab(registry, WEATHERED_CUT_COPPER_SLAB, WEATHERED_DOUBLE_CUT_COPPER_SLAB);

        registry.configure(WEB)
                .set(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.WEB_ENTITY_INSIDE);

        registry.configure(WET_SPONGE)
                .set(BlockComponents.ON_STATE_CHANGED, block -> SpongeBlockHandlers.dry(
                        block,
                        ((CloudLevel) block.getLevel()).getDimension() == CloudLevel.DIMENSION_NETHER
                ));

        configureConcretePowder(registry, WHITE_CONCRETE_POWDER, WHITE_CONCRETE);
        configureShulkerBox(registry, WHITE_SHULKER_BOX);
        configureConcretePowder(registry, YELLOW_CONCRETE_POWDER, YELLOW_CONCRETE);
        configureLeaves(registry, YELLOW_POPLAR_LEAVES, VanillaBlockLoot.leaves(YELLOW_POPLAR_LEAVES, POPLAR_SAPLING, false));
        configureShulkerBox(registry, YELLOW_SHULKER_BOX);

        for (Map.Entry<BlockType, BlockType> sign : SIGNS.entrySet()) {
            PlacementStateHandler placement = StandingWallBlockHandlers.placement(sign.getKey(), sign.getValue());
            for (BlockType type : List.of(sign.getKey(), sign.getValue())) {
                registry.configure(type)
                        .set(BlockComponents.RESOLVE_PLACEMENT_STATE, placement)
                        .set(BlockComponents.CAN_SURVIVE, StandingWallBlockHandlers.CAN_SURVIVE)
                        .set(BlockComponents.UPDATE_SHAPE, StandingWallBlockHandlers.UPDATE_SHAPE)
                        .set(BlockComponents.USE, SignBlockHandlers.USE);
            }
        }

        for (BlockType type : GLAZED_TERRACOTTA) {
            registry.configure(type).set(BlockComponents.RESOLVE_PLACEMENT_STATE, GlazedTerracottaBlockHandlers.RESOLVE_PLACEMENT_STATE);
        }

        for (BlockType type : BlockTypes.values()) {
            if (type.getTraits().contains(BlockTraits.CANDLES)) {
                registry.configure(type)
                        .set(BlockComponents.GET_IGNITED_STATE,
                                BlockIgnitionHandlers.litState(BlockTraits.IS_LIT, true))
                        .set(BlockComponents.ON_EXPLOSION_HIT, CandleBlockHandlers.ON_EXPLOSION_HIT)
                        .set(BlockComponents.CAN_BE_REPLACED, CandleBlockHandlers.CAN_BE_REPLACED)
                        .set(BlockComponents.RESOLVE_PLACEMENT_STATE, CandleBlockHandlers.RESOLVE_PLACEMENT_STATE)
                        .set(BlockComponents.CAN_SURVIVE, CandleBlockHandlers.CAN_SURVIVE)
                        .set(BlockComponents.GET_LOOT,
                                (block, context) -> List.of(ItemStack.from(type.getDefaultState())
                                        .withCount(block.getState().ensureTrait(BlockTraits.CANDLES) + 1)));
            }
        }

        for (BlockType type : NO_LOOT_BLOCKS) {
            registry.configure(type).set(BlockComponents.GET_LOOT, DefaultBlockHandlers.NO_LOOT);
        }

        configureSignalSources(registry);
        configureAnalogOutputs(registry);
        configureCopperBulbs(registry);
        configurePressurePlates(registry);
        configureLightningRods(registry);
        configureTarget(registry);
        configurePistons(registry);
        configureRedstoneConductors(registry);
        configureLightOcclusion(registry);
    }

    private static void configureAnalogOutput(CloudBlockRegistry registry, BlockType type, AnalogOutputHandler handler) {
        registry.configure(type)
                .set(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL, AnalogOutputHandlers.HAS_OUTPUT)
                .set(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL, handler);
    }

    private static void configureAnalogOutputs(CloudBlockRegistry registry) {
        for (BlockEntityType<?> type : List.of(BlockEntityTypes.BARREL, BlockEntityTypes.BLAST_FURNACE, BlockEntityTypes.BREWING_STAND,
                BlockEntityTypes.DISPENSER, BlockEntityTypes.DROPPER, BlockEntityTypes.FURNACE, BlockEntityTypes.HOPPER,
                BlockEntityTypes.SHULKER_BOX, BlockEntityTypes.SMOKER)) {
            for (BlockType block : VanillaBlockEntityBlocks.get(type)) {
                configureAnalogOutput(registry, block, AnalogOutputHandlers.CONTAINER);
            }
        }

        for (BlockType block : VanillaBlockEntityBlocks.get(BlockEntityTypes.CHEST)) {
            configureAnalogOutput(registry, block, AnalogOutputHandlers.CHEST);
        }

        for (BlockType block : VanillaBlockEntityBlocks.get(BlockEntityTypes.CRAFTER)) {
            configureAnalogOutput(registry, block, AnalogOutputHandlers.CRAFTER);
        }

        for (BlockType block : CANDLE_CAKES.values()) {
            configureAnalogOutput(registry, block, AnalogOutputHandlers.CANDLE_CAKE);
        }

        for (BlockType block : COPPER_BULBS) {
            configureAnalogOutput(registry, block, AnalogOutputHandlers.COPPER_BULB);
        }

        configureAnalogOutput(registry, JUKEBOX, AnalogOutputHandlers.JUKEBOX);
        configureAnalogOutput(registry, LECTERN, AnalogOutputHandlers.LECTERN);
        configureAnalogOutput(registry, CHISELED_BOOKSHELF, ChiseledBookshelfBlockHandlers.ANALOG_OUTPUT);
        configureAnalogOutput(registry, DECORATED_POT, DecoratedPotBlockHandlers.ANALOG_OUTPUT);
        configureAnalogOutput(registry, CAKE, AnalogOutputHandlers.CAKE);
        configureAnalogOutput(registry, COMPOSTER, AnalogOutputHandlers.COMPOSTER);
        configureAnalogOutput(registry, BEEHIVE, AnalogOutputHandlers.BEEHIVE);
        configureAnalogOutput(registry, BEE_NEST, AnalogOutputHandlers.BEEHIVE);
        configureAnalogOutput(registry, END_PORTAL_FRAME, AnalogOutputHandlers.END_PORTAL_FRAME);
        configureAnalogOutput(registry, RESPAWN_ANCHOR, AnalogOutputHandlers.RESPAWN_ANCHOR);
        registry.configure(CAULDRON)
                .set(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL, AnalogOutputHandlers.CAULDRON_HAS_OUTPUT)
                .set(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL, AnalogOutputHandlers.CAULDRON);
    }

    private void configureAnvil(CloudBlockRegistry registry, BlockType type) {
        configureFalling(registry, type, SoundTypes.RANDOM_ANVIL_LAND, SoundTypes.RANDOM_ANVIL_BREAK, 2)
                .set(BlockComponents.GET_FALLING_DAMAGE_SOURCE,
                        entity -> DamageSource.of(DamageTypes.FALLING_ANVIL, entity))
                .set(BlockComponents.ON_FALLING_LAND, FallingBlockHandlers.ANVIL_LAND)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, AnvilBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.USE, ContainerBlockHandlers.ANVIL);
    }

    private void configureAquaticBlocks(CloudBlockRegistry registry) {
        registry.configure(FROG_SPAWN)
                .set(BlockComponents.CAN_SURVIVE, FrogspawnBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_STATE_CHANGED, FrogspawnBlockHandlers.ON_STATE_CHANGED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, FrogspawnBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, FrogspawnBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_ENTITY_INSIDE, FrogspawnBlockHandlers.ON_ENTITY_INSIDE);

        registry.configure(KELP)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, KelpBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, KelpBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, KelpBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, KelpBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, KelpBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_REMOVE, KelpBlockHandlers.ON_REMOVE)
                .set(BlockComponents.FERTILIZE, KelpBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, KelpBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, KelpBlockHandlers.GET_PICK_BLOCK);

        registry.configure(REEDS)
                .set(BlockComponents.CAN_SURVIVE, SugarCaneBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, SugarCaneBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, SugarCaneBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, SugarCaneBlockHandlers.ON_TICK)
                .set(BlockComponents.FERTILIZE, SugarCaneBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, SugarCaneBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, SugarCaneBlockHandlers.GET_PICK_BLOCK);

        registry.configure(SEAGRASS)
                .set(BlockComponents.CAN_SURVIVE, UnderwaterPlantBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, UnderwaterPlantBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_DESTROY, UnderwaterPlantBlockHandlers.ON_DESTROY)
                .set(BlockComponents.GET_LOOT, UnderwaterPlantBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, block -> ItemStack.from(SEAGRASS.getDefaultState()))
                .set(BlockComponents.FERTILIZE, UnderwaterPlantBlockHandlers.FERTILIZE);

        for (CoralFamily family : CORALS) {
            configureCoralDeath(registry, family.block(), family.deadBlock())
                    .set(BlockComponents.GET_LOOT,
                            VanillaBlockLoot.silkTouchAlternative(family.block(), family.deadBlock()));

            for (BlockType type : List.of(
                    family.plant(), family.deadPlant(), family.fan(), family.deadFan(), family.wallFan(), family.deadWallFan()
            )) {
                BlockType itemBlock = type == family.wallFan() ? family.fan()
                        : type == family.deadWallFan() ? family.deadFan()
                        : type;

                registry.configure(type)
                        .set(BlockComponents.CAN_SURVIVE, CoralBlockHandlers.CAN_SURVIVE)
                        .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                                VegetationBlockHandlers.checkSurvival(CoralBlockHandlers.CAN_SURVIVE))
                        .set(BlockComponents.GET_LOOT, VanillaBlockLoot.silkTouchOnly(itemBlock))
                        .set(BlockComponents.GET_PICK_BLOCK, block -> ItemStack.from(itemBlock.getDefaultState()));
            }

            configureCoralDeath(registry, family.plant(), family.deadPlant());
            configureCoralDeath(registry, family.fan(), family.deadFan());
            configureCoralDeath(registry, family.wallFan(), family.deadWallFan());

            for (BlockType type : List.of(family.fan(), family.wallFan())) {
                registry.configure(type)
                        .set(BlockComponents.RESOLVE_PLACEMENT_STATE, CoralBlockHandlers.fanPlacement(
                                family.fan(), family.wallFan(), family.deadFan(), family.deadWallFan()
                        ));
            }

            for (BlockType type : List.of(family.deadFan(), family.deadWallFan())) {
                registry.configure(type)
                        .set(BlockComponents.RESOLVE_PLACEMENT_STATE, CoralBlockHandlers.fanPlacement(
                                family.deadFan(), family.deadWallFan(), family.deadFan(), family.deadWallFan()
                        ));
            }
        }
    }

    private void configureBanners(CloudBlockRegistry registry) {
        for (BlockType type : List.of(STANDING_BANNER, WALL_BANNER)) {
            registry.configure(type)
                    .set(BlockComponents.IS_SOLID_SUPPORT, state -> true)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, BannerBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.CAN_SURVIVE, StandingWallBlockHandlers.CAN_SURVIVE)
                    .set(BlockComponents.UPDATE_SHAPE, StandingWallBlockHandlers.UPDATE_SHAPE)
                    .set(BlockComponents.GET_LOOT, BannerBlockHandlers.GET_LOOT)
                    .set(BlockComponents.GET_PICK_BLOCK, BannerBlockHandlers.GET_PICK_BLOCK);
        }
    }

    private void configureBars(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.BARS)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, BarBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.UPDATE_SHAPE, BarBlockHandlers.UPDATE_SHAPE);
        }

        for (BlockType type : VanillaBlockTags.values(BlockTags.GLASS_PANES)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, BarBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.UPDATE_SHAPE, BarBlockHandlers.UPDATE_SHAPE);
        }
    }

    private void configureBed(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.USE, BedBlockHandlers.BED)
                .set(BlockComponents.ON_PLACE, BedBlockHandlers.PLACE)
                .set(BlockComponents.ON_DESTROY, BedBlockHandlers.ON_DESTROY)
                .set(BlockComponents.GET_LOOT, BedBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_PICK_BLOCK, BedBlockHandlers.GET_PICK_BLOCK);
    }

    private void configureBeehives(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockEntityBlocks.get(BlockEntityTypes.BEEHIVE)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, BeehiveBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.GET_LOOT, BeehiveBlockHandlers.GET_LOOT)
                    .set(BlockComponents.ON_DESTROY, BeehiveBlockHandlers.ON_DESTROY)
                    .set(BlockComponents.UPDATE_SHAPE, BeehiveBlockHandlers.UPDATE_SHAPE)
                    .set(BlockComponents.USE, BeehiveBlockHandlers.USE);
        }
    }

    private void configureBell(CloudBlockRegistry registry) {
        configureUsable(registry, BELL, BellBlockHandlers.USE);
        registry.configure(BELL)
                .set(BlockComponents.ON_EXPLOSION_HIT, BellBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, BellBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, BellBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(BellBlockHandlers.UPDATE_POWER))
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, BellBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_PROJECTILE_HIT, BellBlockHandlers.ON_PROJECTILE_HIT);
    }

    private void configureBuildingBlockSlabs(CloudBlockRegistry registry) {
        for (VanillaSlabAndStairFamily family : VanillaBlockFamilies.BUILDING_BLOCKS) {
            configureSlab(registry, family.slab(), family.doubleSlab());
        }
    }

    private void configureCakeSupport(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.IS_SOLID_SUPPORT, state -> true)
                .set(BlockComponents.CAN_SURVIVE, CakeBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(CakeBlockHandlers.CAN_SURVIVE));
    }

    private void configureCampfire(CloudBlockRegistry registry, BlockType type) {
        configureUsable(registry, type, CampfireBlockHandlers.USE);
        registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, CampfireBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.GET_IGNITED_STATE, BlockIgnitionHandlers.litState(BlockTraits.IS_EXTINGUISHED, false))
                .set(BlockComponents.ON_STATE_CHANGED, CampfireBlockHandlers.ON_STATE_CHANGED)
                .set(BlockComponents.ON_LIQUID_CHANGED, CampfireBlockHandlers.ON_LIQUID_CHANGED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, CampfireBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.GET_ENTITY_INSIDE_COLLISION_SHAPE, CampfireBlockHandlers.INSIDE_SHAPE)
                .set(BlockComponents.ON_ENTITY_INSIDE, CampfireBlockHandlers.ON_ENTITY_INSIDE)
                .set(BlockComponents.ON_PROJECTILE_HIT, CampfireBlockHandlers.ON_PROJECTILE_HIT)
                .set(BlockComponents.GET_LOOT, CampfireBlockHandlers.GET_LOOT);
    }

    private void configureCandleCake(CloudBlockRegistry registry, BlockType type, ItemType candle) {
        configureUsable(registry, type, CakeBlockHandlers.candleCake(candle));
        configureCakeSupport(registry, type);
        registry.configure(type)
                .set(BlockComponents.ON_EXPLOSION_HIT, CandleBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.GET_IGNITED_STATE, BlockIgnitionHandlers.litState(BlockTraits.IS_LIT, true))
                .set(BlockComponents.GET_PICK_BLOCK, block -> ItemStack.from(ItemTypes.CAKE))
                .set(BlockComponents.GET_LOOT, (block, context) -> List.of(ItemStack.from(candle)));
    }

    private void configureChests(CloudBlockRegistry registry) {
        VanillaChestBlocks.definitions().forEach((type, definition) -> {
            if (definition.family() == VanillaChestBlocks.Family.ENDER) {
                configureUsable(registry, type, ContainerBlockHandlers.ENDER_CHEST);
                registry.configure(type).set(BlockComponents.GET_LOOT, ChestBlockHandlers.ENDER_CHEST_LOOT);
                return;
            }

            configureUsable(registry, type, ContainerBlockHandlers.CHEST);
            registry.configure(type)
                    .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(ChestBlockHandlers.CHEST_ADDED))
                    .set(BlockComponents.ON_REMOVE, ChestBlockHandlers.CHEST_REMOVED)
                    .set(BlockComponents.ON_PLACE, ChestBlockHandlers.PLACE_CHEST);

            if (definition.family().emitsSignal()) {
                registry.configure(type)
                        .set(BlockComponents.GET_REDSTONE_SIGNAL, ChestBlockHandlers.GET_TRAPPED_SIGNAL)
                        .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, ChestBlockHandlers.GET_DIRECT_TRAPPED_SIGNAL)
                        .set(BlockComponents.IS_SIGNAL_SOURCE, state -> true);
            }

            if (VanillaCopperBlocks.next(type) != null) {
                registry.configure(type)
                        .set(BlockComponents.CAN_RANDOM_TICK, true)
                        .set(BlockComponents.ON_RANDOM_TICK, ChestBlockHandlers.WEATHER_CHEST);
            }
        });
    }

    private void configureClimbingBlocks(CloudBlockRegistry registry) {
        registry.configure(LADDER)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, LadderBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, LadderBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(LadderBlockHandlers.CAN_SURVIVE));

        registry.configure(SCAFFOLDING)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ScaffoldingBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.RESOLVE_PLACEMENT_TARGET, ScaffoldingBlockHandlers::resolvePlacement)
                .set(BlockComponents.CAN_BE_PLACED, block -> true)
                .set(BlockComponents.CAN_SURVIVE, ScaffoldingBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.GET_COLLISION_SHAPE, ScaffoldingBlockHandlers.GET_COLLISION_SHAPE)
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(ScaffoldingBlockHandlers.ON_ADDED))
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, ScaffoldingBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, ScaffoldingBlockHandlers.ON_TICK);

        registry.configure(VINE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, VineBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.RESOLVE_PLACEMENT_TARGET, VineBlockHandlers.RESOLVE_PLACEMENT_TARGET)
                .set(BlockComponents.CAN_BE_REPLACED, VineBlockHandlers.CAN_BE_REPLACED)
                .set(BlockComponents.CAN_SURVIVE, VineBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VineBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, VineBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.shearsOnly(VINE));

        configureGrowingVine(registry, TWISTING_VINES, GrowingVines.TWISTING)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.netherVines(TWISTING_VINES));
        configureGrowingVine(registry, WEEPING_VINES, GrowingVines.WEEPING)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.netherVines(WEEPING_VINES));

        for (BlockType type : List.of(CAVE_VINES, CAVE_VINES_HEAD_WITH_BERRIES, CAVE_VINES_BODY_WITH_BERRIES)) {
            configureGrowingVine(registry, type, GrowingVines.CAVE)
                    .set(BlockComponents.USE, GrowingVines.HARVEST_BERRIES)
                    .set(BlockComponents.GET_LOOT, GrowingVines.CAVE_LOOT)
                    .set(BlockComponents.GET_PICK_BLOCK, GrowingVines.PICK_CAVE_VINE);
        }
    }

    private void configureComparator(CloudBlockRegistry registry, BlockType type) {
        configureUsable(registry, type, ComparatorBlockHandlers.USE);
        registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ComparatorBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_PLACE, ComparatorBlockHandlers.ON_PLACE)
                .set(BlockComponents.READS_ANALOG_OUTPUT_SIGNAL, true)
                .set(BlockComponents.IS_DIODE, true)
                .set(BlockComponents.CAN_SURVIVE, ComparatorBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, ComparatorBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_ADDED, ComparatorBlockHandlers.ON_ADDED)
                .set(BlockComponents.ON_REMOVE, ComparatorBlockHandlers.ON_REMOVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, ComparatorBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, ComparatorBlockHandlers.ON_TICK)
                .set(BlockComponents.IS_SIGNAL_SOURCE, ComparatorBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, ComparatorBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, ComparatorBlockHandlers.GET_REDSTONE_SIGNAL);
    }

    private void configureConcretePowder(CloudBlockRegistry registry, BlockType powderType, BlockType concreteType) {
        configureFalling(registry, powderType, SoundTypes.LAND_SAND, SoundTypes.DIG_SAND)
                .set(BlockComponents.ON_FALLING_LAND, FallingBlockHandlers.solidifyConcretePowder(concreteType));
    }

    private static void configureCopperBulbs(CloudBlockRegistry registry) {
        for (BlockType type : COPPER_BULBS) {
            registry.configure(type)
                    .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(CopperBulbBlockHandlers.ON_PLACED))
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, CopperBulbBlockHandlers.ON_NEIGHBOUR_CHANGED);
        }
    }

    private ComponentBuilder configureCoralDeath(CloudBlockRegistry registry, BlockType living, BlockType dead) {
        return registry.configure(living)
                .set(BlockComponents.ON_STATE_CHANGED, CoralBlockHandlers.ON_STATE_CHANGED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, CoralBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, CoralBlockHandlers.die(dead));
    }

    private void configureCopperGolemStatues(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockEntityBlocks.get(BlockEntityTypes.COPPER_GOLEM_STATUE)) {
            registry.configure(type)
                    .set(BlockComponents.USE, CopperGolemStatueBlockHandlers.USE)
                    .set(BlockComponents.GET_PICK_BLOCK, CopperGolemStatueBlockHandlers.GET_PICK_BLOCK)
                    .set(BlockComponents.GET_LOOT, CopperGolemStatueBlockHandlers.GET_LOOT);
            configureAnalogOutput(registry, type, CopperGolemStatueBlockHandlers.ANALOG_OUTPUT);

            if (VanillaCopperBlocks.next(type) != null) {
                registry.configure(type)
                        .set(BlockComponents.CAN_RANDOM_TICK, true)
                        .set(BlockComponents.ON_RANDOM_TICK, CopperWeatheringBlockHandlers.ON_RANDOM_TICK);
            }
        }
    }

    private void configureDaylightDetectors(CloudBlockRegistry registry) {
        for (BlockType type : List.of(DAYLIGHT_DETECTOR, DAYLIGHT_DETECTOR_INVERTED)) {
            configureUsable(registry, type, DaylightDetectorBlockHandlers.use(SUN_ANGLE));
            registry.configure(type)
                    .set(BlockComponents.ON_TICK, DaylightDetectorBlockHandlers.updateSignalStrength(SUN_ANGLE))
                    .set(BlockComponents.GET_LOOT, DaylightDetectorBlockHandlers.GET_LOOT)
                    .set(BlockComponents.GET_REDSTONE_SIGNAL, DaylightDetectorBlockHandlers.GET_REDSTONE_SIGNAL);
        }
    }

    private void configureDetectorRail(CloudBlockRegistry registry) {
        configureRail(registry, DETECTOR_RAIL)
                .set(BlockComponents.ON_ADDED, DetectorRailBlockHandlers.ON_ADDED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, DetectorRailBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_ENTITY_INSIDE, DetectorRailBlockHandlers.ON_ENTITY_INSIDE)
                .set(BlockComponents.ON_TICK, DetectorRailBlockHandlers.ON_TICK)
                .set(BlockComponents.IS_SIGNAL_SOURCE, DetectorRailBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, DetectorRailBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, DetectorRailBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL)
                .set(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL, AnalogOutputHandlers.HAS_OUTPUT)
                .set(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL, DetectorRailBlockHandlers.GET_ANALOG_OUTPUT_SIGNAL);
    }

    private void configureDoor(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.CAN_SURVIVE, DoorBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_PLACE, new DoorPlaceHandler())
                .set(BlockComponents.GET_LOOT, DoorBlockHandlers.GET_LOOT)
                .set(BlockComponents.CAN_OPEN_BY_WIND_CHARGE, !SIGNAL_ONLY_OPENABLES.contains(type))
                .set(BlockComponents.USE, openableByHand(type, DoorBlockHandlers.USE))
                .set(BlockComponents.ON_EXPLOSION_HIT, DoorBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.UPDATE_SHAPE, DoorBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, DoorBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_DESTROY, DoorBlockHandlers.ON_DESTROY);
    }

    private void configureDoublePlant(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.CAN_SURVIVE, VegetationBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_DESTROY, VegetationBlockHandlers.DOUBLE_PLANT_DESTROY)
                .set(BlockComponents.ON_PLACE, new DoublePlantPlaceHandler())
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.DOUBLE_PLANT_NEIGHBOUR_CHANGED);
    }

    private void configureDryVegetation(CloudBlockRegistry registry) {
        SurviveBlockHandler survival = VegetationBlockHandlers.supportedBy(BlockTags.SUPPORTS_DRY_VEGETATION);
        for (BlockType type : List.of(DEADBUSH, SHORT_DRY_GRASS, TALL_DRY_GRASS)) {
            registry.configure(type)
                    .set(BlockComponents.CAN_SURVIVE, survival)
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.checkSurvival(survival));
        }

        registry.configure(DEADBUSH).set(BlockComponents.GET_LOOT, VanillaBlockLoot.deadBush());
        registry.configure(SHORT_DRY_GRASS)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.shearsOrSilkTouchOnly(SHORT_DRY_GRASS))
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.replaceWith(TALL_DRY_GRASS));
        registry.configure(TALL_DRY_GRASS)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.shearsOrSilkTouchOnly(TALL_DRY_GRASS))
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.spreadToEmptyNeighbor(SHORT_DRY_GRASS, survival));
    }

    private ComponentBuilder configureFalling(
            CloudBlockRegistry registry,
            BlockType type,
            SoundType landingSound,
            SoundType breakSound
    ) {
        return configureFalling(registry, type, landingSound, breakSound, 0);
    }

    private ComponentBuilder configureFalling(
            CloudBlockRegistry registry,
            BlockType type,
            SoundType landingSound,
            SoundType breakSound,
            float damagePerBlock
    ) {
        ComplexBlockHandler scheduleNeighbourFall = FallingBlockHandlers.scheduleFall(FALL_NEIGHBOUR_DELAY);
        return registry.configure(type)
                .set(BlockComponents.IS_FREE_TO_FALL, FallingBlockHandlers.IS_FREE_TO_FALL)
                .set(BlockComponents.START_FALLING,
                        FallingBlockHandlers.startFalling(landingSound, breakSound, damagePerBlock, MAXIMUM_FALL_DAMAGE))
                .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(FallingBlockHandlers.scheduleFall(FALL_PLACEMENT_DELAY)))
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> scheduleNeighbourFall.execute(block))
                .set(BlockComponents.ON_TICK, FallingBlockHandlers.ON_TICK);
    }

    private void configureFenceGates(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.FENCE_GATE)) {
            registry.configure(type)
                    .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.FENCE_GATE_BLOCK_SUPPORT_SHAPE)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, FenceGateBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.USE, FenceGateBlockHandlers.USE)
                .set(BlockComponents.ON_EXPLOSION_HIT, FenceGateBlockHandlers.ON_EXPLOSION_HIT)
                    .set(BlockComponents.UPDATE_SHAPE, FenceGateBlockHandlers.UPDATE_SHAPE)
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, FenceGateBlockHandlers.ON_NEIGHBOUR_CHANGED);
        }
    }

    private void configureFences(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.FENCE)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, FenceBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.UPDATE_SHAPE, FenceBlockHandlers.UPDATE_SHAPE);
        }
    }

    private void configureFlowerBed(CloudBlockRegistry registry, BlockType type) {
        configureSinglePlant(registry, type);
        configureSegmentedGroundCover(registry, type)
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.growFlowerBed(type))
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.segmentedGroundCover(type));
    }

    private ComponentBuilder configureSegmentedGroundCover(CloudBlockRegistry registry, BlockType type) {
        return registry.configure(type)
                .set(BlockComponents.CAN_BE_REPLACED, VegetationBlockHandlers.SEGMENTED_COVER_REPLACEABLE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, VegetationBlockHandlers.SEGMENTED_COVER_PLACEMENT);
    }

    private void configureFurnace(CloudBlockRegistry registry, BlockType type, UseBlockHandler use) {
        configureUsable(registry, type, use);
        registry.configure(type).set(BlockComponents.GET_LOOT, FurnaceBlockHandlers.GET_LOOT);
    }

    private ComponentBuilder configureGrowingVine(CloudBlockRegistry registry, BlockType type, GrowingVines vine) {
        return registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, vine.placement())
                .set(BlockComponents.CAN_SURVIVE, vine.survival())
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, vine.neighborChanged())
                .set(BlockComponents.ON_TICK, vine.supportTick())
                .set(BlockComponents.CAN_RANDOM_TICK, type != CAVE_VINES_BODY_WITH_BERRIES)
                .set(BlockComponents.ON_RANDOM_TICK, vine.growthTick())
                .set(BlockComponents.FERTILIZE, vine.fertilizer());
    }

    private void configureHangingSign(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, HangingSignBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, HangingSignBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, HangingSignBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.OUTLINE_BLOCK_SUPPORT_SHAPE)
                .set(BlockComponents.USE, SignBlockHandlers.USE);
    }

    private void configureItemFrame(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ItemFrameBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, ItemFrameBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_PLACE, ItemFrameBlockHandlers.ON_PLACE)
                .set(BlockComponents.USE, ItemFrameBlockHandlers.USE)
                .set(BlockComponents.ATTACK, ItemFrameBlockHandlers.ATTACK)
                .set(BlockComponents.ON_PROJECTILE_HIT, ItemFrameBlockHandlers.ON_PROJECTILE_HIT)
                .set(BlockComponents.ON_EXPLOSION_HIT, ItemFrameBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.GET_EXPLOSION_LOOT, ItemFrameBlockHandlers.GET_LOOT)
                .set(BlockComponents.EXPLOSION_LOOT_DECAYS, block -> false)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, ItemFrameBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.GET_LOOT, ItemFrameBlockHandlers.GET_LOOT)
                .set(BlockComponents.ON_DESTROY, ItemFrameBlockHandlers.ON_DESTROY);
    }

    private void configureLanterns(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.LANTERNS)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, LanternBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.CAN_SURVIVE, LanternBlockHandlers.CAN_SURVIVE)
                    .set(BlockComponents.UPDATE_SHAPE, LanternBlockHandlers.UPDATE_SHAPE);

            if (VanillaCopperBlocks.next(type) != null) {
                registry.configure(type)
                        .set(BlockComponents.CAN_RANDOM_TICK, true)
                        .set(BlockComponents.ON_RANDOM_TICK, CopperWeatheringBlockHandlers.ON_RANDOM_TICK);
            }
        }
    }

    private void configureLeaves(CloudBlockRegistry registry, BlockType type, BlockLootHandler loot) {
        registry.configure(type)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.EMPTY_BLOCK_SUPPORT_SHAPE)
                .set(BlockComponents.GET_LOOT, loot);
    }

    private static void configureLightOcclusion(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.SLAB)) {
            registry.configure(type).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, LightOcclusionBlockHandlers.OUTLINE);
        }

        for (BlockType type : VanillaBlockTags.values(BlockTags.STAIRS)) {
            registry.configure(type).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, LightOcclusionBlockHandlers.STAIRS);
        }

        for (BlockType type : List.of(
                DAYLIGHT_DETECTOR, DAYLIGHT_DETECTOR_INVERTED, ENCHANTING_TABLE, FARMLAND, GRASS_PATH, SNOW_LAYER
        )) {
            registry.configure(type).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, LightOcclusionBlockHandlers.OUTLINE);
        }

        for (BlockType type : List.of(SCULK_SENSOR, CALIBRATED_SCULK_SENSOR, SCULK_SHRIEKER)) {
            registry.configure(type).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, state -> CloudVoxelShapes.box(0, 0, 0, 1, 0.5f, 1));
        }

        for (BlockType type : List.of(ACACIA_SHELF, BAMBOO_SHELF, BIRCH_SHELF, CHERRY_SHELF, CRIMSON_SHELF,
                DARK_OAK_SHELF, JUNGLE_SHELF, MANGROVE_SHELF, OAK_SHELF, PALE_OAK_SHELF, POPLAR_SHELF,
                SPRUCE_SHELF, WARPED_SHELF)) {
            registry.configure(type).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, LightOcclusionBlockHandlers.SHELF);
        }

        registry.configure(LECTERN).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, LightOcclusionBlockHandlers.LECTERN);
        registry.configure(END_PORTAL_FRAME)
                .set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, LightOcclusionBlockHandlers.END_PORTAL_FRAME);
        registry.configure(STONECUTTER_BLOCK).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE,
                state -> CloudVoxelShapes.box(0, 0, 0, 1, 9 / 16f, 1));
        for (BlockType type : List.of(PISTON, STICKY_PISTON, PISTON_ARM_COLLISION, STICKY_PISTON_ARM_COLLISION)) {
            registry.configure(type).set(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, BlockState::getCollisionShape);
        }
    }

    private static void configureLightningRods(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.LIGHTNING_RODS)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, LightningRodBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.ON_LIGHTNING_HIT, LightningRodBlockHandlers.ON_LIGHTNING_HIT)
                    .set(BlockComponents.ON_TICK, LightningRodBlockHandlers.ON_TICK)
                    .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(LightningRodBlockHandlers.ON_PLACED))
                    .set(BlockComponents.ON_REMOVE, LightningRodBlockHandlers.ON_REMOVE)
                    .set(BlockComponents.IS_SIGNAL_SOURCE, LightningRodBlockHandlers.IS_SIGNAL_SOURCE)
                    .set(BlockComponents.GET_REDSTONE_SIGNAL, LightningRodBlockHandlers.GET_REDSTONE_SIGNAL)
                    .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, LightningRodBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL);
        }
    }

    private ComponentBuilder configureLiquid(CloudBlockRegistry registry, BlockType blockType, LiquidType liquidType) {
        CloudBlockType.require(blockType).bindLiquidType(liquidType);
        return registry.configure(blockType).set(BlockComponents.ON_LIQUID_TICK, LiquidBlockHandlers::tick);
    }

    private void configureMultifaceBlocks(CloudBlockRegistry registry) {
        for (BlockType type : List.of(GLOW_LICHEN, RESIN_CLUMP, SCULK_VEIN)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_TARGET, MultifaceBlockHandlers.RESOLVE_PLACEMENT_TARGET)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, MultifaceBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.CAN_BE_REPLACED, MultifaceBlockHandlers.CAN_BE_REPLACED)
                    .set(BlockComponents.CAN_SURVIVE, MultifaceBlockHandlers.CAN_SURVIVE)
                    .set(BlockComponents.UPDATE_SHAPE, MultifaceBlockHandlers.UPDATE_SHAPE);
        }

        registry.configure(GLOW_LICHEN)
                .set(BlockComponents.FERTILIZE, MultifaceBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.multiface(VanillaBlockLoot.shearsOnly(GLOW_LICHEN)));

        registry.configure(RESIN_CLUMP)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.multiface((_, _) ->
                        List.of(ItemStack.from(ItemTypes.RESIN_CLUMP))));

        registry.configure(SCULK_VEIN)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.multiface(VanillaBlockLoot.silkTouchOnly(SCULK_VEIN)));
    }

    private void configureOre(CloudBlockRegistry registry, BlockType type, OreLoot loot) {
        registry.configure(type)
                .set(BlockComponents.GET_LOOT, (block, context) -> loot.drops(context))
                .set(BlockComponents.GET_EXPERIENCE, (block, context) -> loot.experience(context));
    }

    private static void configurePistons(CloudBlockRegistry registry) {
        for (Pistons.PistonType piston : PISTONS.types()) {
            registry.configure(piston.base())
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, PistonBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.GET_OUTLINE_SHAPE, PistonBlockHandlers.GET_OUTLINE_SHAPE)
                    .set(BlockComponents.GET_COLLISION_SHAPE, PistonBlockHandlers.GET_COLLISION_SHAPE)
                    .set(BlockComponents.ON_ADDED, DefaultBlockHandlers.whenPlaced(PistonBlockHandlers.placed(PISTONS, piston)))
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, PistonBlockHandlers.neighborChanged(PISTONS))
                    .set(BlockComponents.ON_BLOCK_EVENT, PistonBlockHandlers.blockEvent(PISTONS, piston));
            registry.configure(piston.head())
                    .set(BlockComponents.GET_OUTLINE_SHAPE, PistonHeadBlockHandlers.GET_OUTLINE_SHAPE)
                    .set(BlockComponents.GET_COLLISION_SHAPE, PistonHeadBlockHandlers.GET_COLLISION_SHAPE)
                    .set(BlockComponents.GET_PICK_BLOCK, PistonHeadBlockHandlers.pickBlock(piston))
                    .set(BlockComponents.CAN_SURVIVE, PistonHeadBlockHandlers.canSurvive(PISTONS))
                    .set(BlockComponents.UPDATE_SHAPE, PistonHeadBlockHandlers.updateShape(PISTONS))
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, PistonHeadBlockHandlers.neighborChanged(PISTONS))
                    .set(BlockComponents.ON_DESTROY, PistonHeadBlockHandlers.destroy(PISTONS))
                    .set(BlockComponents.ON_REMOVE, PistonHeadBlockHandlers.remove(PISTONS));
        }

        registry.configure(PISTONS.movingBlock())
                .set(BlockComponents.GET_COLLISION_SHAPE, MovingBlockHandlers.GET_COLLISION_SHAPE)
                .set(BlockComponents.GET_LOOT, MovingBlockHandlers.GET_LOOT)
                .set(BlockComponents.EXPLOSION_LOOT_DECAYS, MovingBlockHandlers.EXPLOSION_LOOT_DECAYS);
    }

    private void configurePoweredRail(CloudBlockRegistry registry, BlockType type) {
        configureRail(registry, type)
                .set(BlockComponents.ON_ADDED, RailBlockHandlers.ON_ADDED)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, PoweredRailBlockHandlers.ON_NEIGHBOUR_CHANGED);
    }

    private static void configurePressurePlates(CloudBlockRegistry registry) {
        PRESSURE_PLATES.forEach((type, plate) -> registry.configure(type)
                .set(BlockComponents.CAN_SURVIVE, PressurePlateBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, PressurePlateBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_ENTITY_INSIDE, PressurePlateBlockHandlers.entityInside(plate))
                .set(BlockComponents.ON_TICK, PressurePlateBlockHandlers.tick(plate))
                .set(BlockComponents.ON_REMOVE, PressurePlateBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, PressurePlateBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, PressurePlateBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, PressurePlateBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL));
    }

    private ComponentBuilder configureRail(CloudBlockRegistry registry, BlockType type) {
        return registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, RailBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, RailBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_REMOVE, RailBlockHandlers.ON_REMOVE);
    }

    private static void configureRedstoneConductors(CloudBlockRegistry registry) {
        for (BlockType type : BlockTypes.values()) {
            if (type.is(BlockTags.LEAVES)) {
                registry.configure(type).set(BlockComponents.CONDUCTS_REDSTONE, state -> false);
            }
        }

        for (BlockType type : NON_CONDUCTORS) {
            registry.configure(type).set(BlockComponents.CONDUCTS_REDSTONE, state -> false);
        }

        for (BlockType type : FORCED_CONDUCTORS) {
            registry.configure(type).set(BlockComponents.CONDUCTS_REDSTONE, state -> true);
        }
    }

    private void configureRedstoneLamp(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, RedstoneLampBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, RedstoneLampBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, RedstoneLampBlockHandlers.ON_TICK);
    }

    private void configureRedstoneTorch(CloudBlockRegistry registry, BlockType type) {
        configureTorch(registry, type);
        registry.configure(type)
                .set(BlockComponents.ON_TICK, RedstoneTorchBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, RedstoneTorchBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_ADDED, RedstoneTorchBlockHandlers.ON_ADDED)
                .set(BlockComponents.ON_REMOVE, RedstoneTorchBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, RedstoneTorchBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, RedstoneTorchBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, RedstoneTorchBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL);
    }

    private void configureRepeater(CloudBlockRegistry registry, BlockType type) {
        configureUsable(registry, type, RepeaterBlockHandlers.USE);
        registry.configure(type)
                .set(BlockComponents.IS_DIODE, true)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, RepeaterBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.ON_PLACE, RepeaterBlockHandlers.ON_PLACE)
                .set(BlockComponents.CAN_SURVIVE, RepeaterBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, RepeaterBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_ADDED, RepeaterBlockHandlers.ON_ADDED)
                .set(BlockComponents.ON_REMOVE, RepeaterBlockHandlers.ON_REMOVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, RepeaterBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_TICK, RepeaterBlockHandlers.ON_TICK)
                .set(BlockComponents.IS_SIGNAL_SOURCE, RepeaterBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, RepeaterBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, RepeaterBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.CONNECTS_TO_REDSTONE_WIRE, RepeaterBlockHandlers.CONNECTS_TO_REDSTONE_WIRE);
    }

    private static void configureSculkSensor(CloudBlockRegistry registry, BlockType type, SculkSensorHandlers behavior) {
        registry.configure(type)
                .set(SculkSensorHandlers.COMPONENT, behavior)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, (state, _, player, _, _) -> behavior.placementState(state, player))
                .set(BlockComponents.ON_ADDED, SculkSensorHandlers.ON_ADDED)
                .set(BlockComponents.ON_REMOVE, SculkSensorHandlers.ON_REMOVE)
                .set(BlockComponents.ON_TICK, behavior::tick)
                .set(BlockComponents.ON_STEP_ON, behavior::stepOn)
                .set(BlockComponents.IS_SIGNAL_SOURCE, _ -> true)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, behavior::signal)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, behavior::directSignal)
                .set(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL, _ -> true)
                .set(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL, SculkSensorHandlers.GET_ANALOG_OUTPUT_SIGNAL);
    }

    private void configureShulkerBox(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, DefaultBlockHandlers.SHULKER_BOX_BLOCK_SUPPORT_SHAPE)
                .set(BlockComponents.GET_COLLISION_SHAPE, DefaultBlockHandlers.SHULKER_BOX_COLLISION_SHAPE)
                .set(BlockComponents.GET_OUTLINE_SHAPE, DefaultBlockHandlers.SHULKER_BOX_OUTLINE_SHAPE)
                .set(BlockComponents.GET_LOOT, ShulkerBoxBlockHandlers.GET_LOOT)
                .set(BlockComponents.GET_CREATIVE_LOOT, ShulkerBoxBlockHandlers.GET_CREATIVE_LOOT)
                .set(BlockComponents.EXPLOSION_LOOT_DECAYS, block -> false)
                .set(BlockComponents.ON_PLACE, new ShulkerBoxPlaceHandler())
                .set(BlockComponents.USE, ContainerBlockHandlers.SHULKER_BOX);
    }

    private static void configureSignalSources(CloudBlockRegistry registry) {
        for (BlockType type : List.of(DAYLIGHT_DETECTOR, DAYLIGHT_DETECTOR_INVERTED, JUKEBOX)) {
            registry.configure(type).set(BlockComponents.IS_SIGNAL_SOURCE, state -> true);
        }
    }

    private void configureSinglePlant(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.CAN_SURVIVE, VegetationBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.NEIGHBOUR_CHANGED);
    }

    private void configureSkulls(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockEntityBlocks.get(BlockEntityTypes.SKULL)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, SkullBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.ON_PLACE, SkullBlockHandlers.ON_PLACE);
        }

        for (BlockType type : List.of(DRAGON_HEAD, PIGLIN_HEAD)) {
            registry.configure(type)
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, SkullBlockHandlers.ON_NEIGHBOUR_CHANGED);
        }
    }

    private void configureSlab(CloudBlockRegistry registry, BlockType slabType, BlockType doubleSlabType) {
        SlabFamily family = new SlabFamily(slabType, doubleSlabType);
        CloudBlockType.require(slabType).bindSlabFamily(family);
        CloudBlockType.require(doubleSlabType).bindSlabFamily(family);
        registry.configure(slabType)
                .set(BlockComponents.CAN_BE_REPLACED, SlabBlockHandlers.replacement(family))
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, SlabBlockHandlers.placement(family))
                .set(BlockComponents.RESOLVE_PLACEMENT_TARGET, SlabBlockHandlers.target(family));
        registry.configure(doubleSlabType).set(BlockComponents.GET_LOOT,
                VanillaBlockLoot.doubleSlab(family.single()));
    }

    private static ComponentBuilder configureSpeleothem(CloudBlockRegistry registry, BlockType type) {
        return registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, SpeleothemBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, SpeleothemBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.START_FALLING, SpeleothemBlockHandlers.START_FALLING)
                .set(BlockComponents.UPDATE_SHAPE, SpeleothemBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_TICK, SpeleothemBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_PROJECTILE_HIT, SpeleothemBlockHandlers.ON_PROJECTILE_HIT)
                .set(BlockComponents.BREAKS_ON_LANDING, true)
                .set(BlockComponents.GET_FALLING_DAMAGE_SOURCE,
                        entity -> DamageSource.of(DamageTypes.FALLING_STALACTITE, entity));
    }

    private void configureStairs(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.STAIRS)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, StairBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.UPDATE_SHAPE, StairBlockHandlers.UPDATE_SHAPE);
        }
    }

    private void configureStoneButton(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, ButtonBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, ButtonBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL)
                .set(BlockComponents.BUTTON_PRESS_DURATION_TICKS, ButtonBlockHandlers.STONE_PRESS_TICKS)
                .set(BlockComponents.CAN_SURVIVE, ButtonBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ButtonBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.USE, ButtonBlockHandlers.USE)
                .set(BlockComponents.ON_EXPLOSION_HIT, ButtonBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.ON_TICK, ButtonBlockHandlers.ON_TICK)
                .set(BlockComponents.UPDATE_SHAPE, ButtonBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_REMOVE, ButtonBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, ButtonBlockHandlers.IS_SIGNAL_SOURCE);
    }

    private static void configureTarget(CloudBlockRegistry registry) {
        registry.configure(TARGET)
                .set(BlockComponents.ON_PROJECTILE_HIT, TargetBlockHandlers.ON_PROJECTILE_HIT)
                .set(BlockComponents.ON_TICK, TargetBlockHandlers.ON_TICK)
                .set(BlockComponents.ON_REMOVE, TargetBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, TargetBlockHandlers.IS_SIGNAL_SOURCE)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, TargetBlockHandlers.GET_REDSTONE_SIGNAL);
    }

    private void configureTorch(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.CAN_SURVIVE, TorchBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, TorchBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.UPDATE_SHAPE, TorchBlockHandlers.UPDATE_SHAPE);
    }

    private void configureTrapdoor(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, TrapdoorBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_OPEN_BY_WIND_CHARGE, !SIGNAL_ONLY_OPENABLES.contains(type))
                .set(BlockComponents.USE, openableByHand(type, TrapdoorBlockHandlers.USE))
                .set(BlockComponents.ON_EXPLOSION_HIT, TrapdoorBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, TrapdoorBlockHandlers.ON_NEIGHBOUR_CHANGED);
    }

    private void configureUsable(CloudBlockRegistry registry, BlockType type, UseBlockHandler handler) {
        registry.configure(type)
                .set(BlockComponents.USE, handler);
    }

    private void configureVegetation(CloudBlockRegistry registry) {
        for (BlockType type : SINGLE_PLANTS) {
            configureSinglePlant(registry, type);
        }

        configureDryVegetation(registry);

        for (BlockType type : List.of(BROWN_MUSHROOM, RED_MUSHROOM)) {
            registry.configure(type)
                    .set(BlockComponents.CAN_SURVIVE, VegetationBlockHandlers.CENTER_SUPPORTED)
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                            VegetationBlockHandlers.checkSurvival(VegetationBlockHandlers.CENTER_SUPPORTED));
        }

        registry.configure(CACTUS_FLOWER)
                .set(BlockComponents.CAN_SURVIVE, VegetationBlockHandlers.CACTUS_FLOWER_CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(VegetationBlockHandlers.CACTUS_FLOWER_CAN_SURVIVE));

        registry.configure(SHORT_GRASS)
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.growInto(TALL_GRASS))
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.grass(SHORT_GRASS));

        registry.configure(FERN)
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.growInto(LARGE_FERN))
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.grass(FERN));

        registry.configure(RED_SHRUB)
                .set(BlockComponents.FERTILIZE,
                        VegetationBlockHandlers.spreadToEmptyNeighbor(RED_SHRUB, VegetationBlockHandlers.CAN_SURVIVE));

        registry.configure(SHELF_MUSHROOM)
                .set(BlockComponents.BOUNCE_RESTITUTION, 0.75f)
                .set(BlockComponents.FALL_DISTANCE_REDUCTION, 0.5f)
                .set(BlockComponents.ON_BOUNCE, ShelfMushroomBlockHandlers.ON_BOUNCE)
                .set(BlockComponents.CAN_SURVIVE, ShelfMushroomBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ShelfMushroomBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.UPDATE_SHAPE, ShelfMushroomBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.FERTILIZE, ShelfMushroomBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, ShelfMushroomBlockHandlers.GET_LOOT);

        SurviveBlockHandler witherRoseSurvival = VegetationBlockHandlers.supportedBy(BlockTags.SUPPORTS_WITHER_ROSE);
        registry.configure(WITHER_ROSE)
                .set(BlockComponents.CAN_SURVIVE, witherRoseSurvival)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.checkSurvival(witherRoseSurvival))
                .set(BlockComponents.ON_ENTITY_INSIDE, VegetationBlockHandlers.WITHER_ROSE_ENTITY_INSIDE);
        registry.configure(OPEN_EYEBLOSSOM)
                .set(BlockComponents.ON_ENTITY_INSIDE, VegetationBlockHandlers.EYEBLOSSOM_ENTITY_INSIDE);
        registry.configure(CLOSED_EYEBLOSSOM)
                .set(BlockComponents.ON_ENTITY_INSIDE, VegetationBlockHandlers.EYEBLOSSOM_ENTITY_INSIDE);
        configureFlowerBed(registry, PINK_PETALS);
        configureFlowerBed(registry, WILDFLOWERS);
        configureSegmentedGroundCover(registry, LEAF_LITTER)
                .set(BlockComponents.CAN_SURVIVE, VegetationBlockHandlers.LEAF_LITTER_CAN_SURVIVE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.leafLitter())
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED,
                        VegetationBlockHandlers.checkSurvival(VegetationBlockHandlers.LEAF_LITTER_CAN_SURVIVE));
        registry.configure(GRASS_BLOCK)
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.spreadGroundCover());

        for (BlockType type : DOUBLE_PLANTS) {
            configureDoublePlant(registry, type);
        }

        registry.configure(TALL_GRASS).set(BlockComponents.GET_LOOT, VanillaBlockLoot.tallGrass());
        registry.configure(LARGE_FERN).set(BlockComponents.GET_LOOT, VanillaBlockLoot.largeFern());

        for (BlockType type : RENEWABLE_TALL_FLOWERS) {
            registry.configure(type).set(BlockComponents.FERTILIZE, VegetationBlockHandlers.duplicate(type));
        }
    }

    private void configureWalls(CloudBlockRegistry registry) {
        for (BlockType type : VanillaBlockTags.values(BlockTags.WALLS)) {
            registry.configure(type)
                    .set(BlockComponents.RESOLVE_PLACEMENT_STATE, WallBlockHandlers.RESOLVE_PLACEMENT_STATE)
                    .set(BlockComponents.UPDATE_SHAPE, WallBlockHandlers.UPDATE_SHAPE);
        }
    }

    private void configureWoodenButton(CloudBlockRegistry registry, BlockType type) {
        registry.configure(type)
                .set(BlockComponents.GET_REDSTONE_SIGNAL, ButtonBlockHandlers.GET_REDSTONE_SIGNAL)
                .set(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, ButtonBlockHandlers.GET_DIRECT_REDSTONE_SIGNAL)
                .set(BlockComponents.BUTTON_PRESS_DURATION_TICKS, ButtonBlockHandlers.WOODEN_PRESS_TICKS)
                .set(BlockComponents.CAN_SURVIVE, ButtonBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, ButtonBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.USE, ButtonBlockHandlers.USE)
                .set(BlockComponents.ON_EXPLOSION_HIT, ButtonBlockHandlers.ON_EXPLOSION_HIT)
                .set(BlockComponents.ON_TICK, ButtonBlockHandlers.ON_TICK)
                .set(BlockComponents.UPDATE_SHAPE, ButtonBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_REMOVE, ButtonBlockHandlers.ON_REMOVE)
                .set(BlockComponents.IS_SIGNAL_SOURCE, ButtonBlockHandlers.IS_SIGNAL_SOURCE);
    }

    private UseBlockHandler openableByHand(BlockType type, UseBlockHandler handler) {
        return SIGNAL_ONLY_OPENABLES.contains(type) ? (_, _, _, _, _) -> UseResult.PASS : handler;
    }

    private record CoralFamily(BlockType block, BlockType deadBlock, BlockType plant, BlockType deadPlant,
                               BlockType fan, BlockType deadFan, BlockType wallFan, BlockType deadWallFan) {
    }
}
