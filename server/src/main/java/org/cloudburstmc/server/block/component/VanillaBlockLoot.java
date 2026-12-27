package org.cloudburstmc.server.block.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.server.block.CloudBlockConnections;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static java.util.Objects.requireNonNull;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class VanillaBlockLoot {

    private static final float[] NORMAL_SAPLING_CHANCES = {0.05f, 0.0625f, 0.083333336f, 0.1f};
    private static final float[] JUNGLE_SAPLING_CHANCES = {0.025f, 0.027777778f, 0.03125f, 0.041666668f, 0.1f};
    private static final float[] STICK_CHANCES = {0.02f, 0.022222223f, 0.025f, 0.033333335f, 0.1f};
    private static final float[] NETHER_VINE_CHANCES = {0.33f, 0.55f, 0.77f, 1.0f};
    private static final float[] APPLE_CHANCES = {0.005f, 0.0055555557f, 0.00625f, 0.008333334f, 0.025f};

    public static BlockLootHandler doubleSlab(BlockType single) {
        requireNonNull(single, "single");
        return (block, context) -> List.of(blockItem(single, 2));
    }

    public static BlockLootHandler silkTouchAlternative(BlockType silkTouchDrop, BlockType normalDrop) {
        requireNonNull(silkTouchDrop, "silkTouchDrop");
        requireNonNull(normalDrop, "normalDrop");
        return (block, context) -> List.of(blockItem(hasSilkTouch(context) ? silkTouchDrop : normalDrop, 1));
    }

    public static BlockLootHandler silkTouchOnly(BlockType drop) {
        requireNonNull(drop, "drop");
        return (block, context) -> hasSilkTouch(context) ? List.of(blockItem(drop, 1)) : List.of();
    }

    public static BlockLootHandler multiface(BlockLootHandler loot) {
        return (block, context) -> {
            int count = Integer.bitCount(CloudBlockConnections.multifaceMask(block.getState()));
            return loot.execute(block, context).stream().map(item -> item.withCount(count)).toList();
        };
    }

    public static BlockLootHandler shearsOnly(BlockType drop) {
        requireNonNull(drop, "drop");
        return (block, context) -> hasShears(context) ? List.of(blockItem(drop, 1)) : List.of();
    }

    public static BlockLootHandler shearsOrSilkTouchOnly(BlockType drop) {
        requireNonNull(drop, "drop");
        return (block, context) -> hasShears(context) || hasSilkTouch(context) ? List.of(blockItem(drop, 1)) : List.of();
    }

    public static BlockLootHandler deadBush() {
        return (block, context) -> {
            if (hasShears(context)) {
                return List.of(blockItem(BlockTypes.DEADBUSH, 1));
            }

            int sticks = context.random().nextInt(3);
            return sticks == 0 ? List.of() : List.of(ItemStack.from(ItemTypes.STICK, sticks));
        };
    }

    public static BlockLootHandler grass(BlockType drop) {
        requireNonNull(drop, "drop");
        return (block, context) -> {
            if (hasShears(context)) {
                return List.of(blockItem(drop, 1));
            }

            if (context.random().nextFloat() >= 0.125f) {
                return List.of();
            }

            int fortune = fortuneLevel(context);
            return List.of(ItemStack.from(ItemTypes.WHEAT_SEEDS, 1 + context.random().nextInt(fortune * 2 + 1)));
        };
    }

    public static BlockLootHandler tallGrass() {
        return (block, context) -> {
            if (hasShears(context)) {
                return List.of(blockItem(BlockTypes.SHORT_GRASS, 2));
            }

            return context.random().nextFloat() < 0.125f ? List.of(ItemStack.from(ItemTypes.WHEAT_SEEDS)) : List.of();
        };
    }

    public static BlockLootHandler largeFern() {
        return (block, context) -> hasShears(context) ? List.of(blockItem(BlockTypes.FERN, 2)) : List.of();
    }

    public static BlockLootHandler netherVines(BlockType drop) {
        requireNonNull(drop, "drop");
        return (block, context) -> hasShears(context) || hasSilkTouch(context)
                || passesChance(context, NETHER_VINE_CHANCES, fortuneLevel(context))
                ? List.of(blockItem(drop, 1)) : List.of();
    }

    public static BlockLootHandler sweetBerryBush() {
        return (block, context) -> {
            int age = block.getState().ensureTrait(BlockTraits.GROWTH);
            if (age < 2) {
                return List.of();
            }

            int count = context.random().nextInt(age == 2 ? 1 : 2, age == 2 ? 3 : 4);
            count += context.random().nextInt(fortuneLevel(context) + 1);
            return List.of(ItemStack.from(ItemTypes.SWEET_BERRIES, count));
        };
    }

    public static BlockLootHandler crop(ItemType produce, ItemType seed) {
        requireNonNull(produce, "produce");
        requireNonNull(seed, "seed");
        return (block, context) -> {
            if (!isMature(block)) {
                return List.of(ItemStack.from(seed));
            }

            int seeds = successes(context, 3 + fortuneLevel(context), 4 / 7f);
            return seeds == 0 ? List.of(ItemStack.from(produce)) : List.of(ItemStack.from(produce), ItemStack.from(seed, seeds));
        };
    }

    public static BlockLootHandler potatoes() {
        BlockLootHandler crop = crop(ItemTypes.POTATO, ItemTypes.POTATO);
        return (block, context) -> {
            List<ItemStack> drops = new ArrayList<>(crop.execute(block, context));
            if (isMature(block) && context.random().nextFloat() < 0.02f) {
                drops.add(ItemStack.from(ItemTypes.POISONOUS_POTATO));
            }
            return drops;
        };
    }

    public static BlockLootHandler stem(ItemType seed) {
        requireNonNull(seed, "seed");
        return (block, context) -> {
            int seeds = successes(context, 3, (block.requireComponent(BlockComponents.CROP_GROWTH).getStage(block.getState()) + 1) / 15f);
            return seeds == 0 ? List.of() : List.of(ItemStack.from(seed, seeds));
        };
    }

    public static BlockLootHandler torchflowerCrop() {
        return (block, context) -> List.of(ItemStack.from(ItemTypes.TORCHFLOWER_SEEDS));
    }

    public static BlockLootHandler pitcherCrop() {
        return (block, context) -> List.of(ItemStack.from(isMature(block) ? ItemTypes.PITCHER_PLANT : ItemTypes.PITCHER_POD));
    }

    public static BlockLootHandler cocoa() {
        return (block, context) -> List.of(ItemStack.from(ItemTypes.COCOA_BEANS, isMature(block) ? 3 : 1));
    }

    public static BlockLootHandler netherWart() {
        return (block, context) -> {
            int count = isMature(block) ? context.random().nextInt(2, 5) + context.random().nextInt(fortuneLevel(context) + 1) : 1;
            return List.of(ItemStack.from(ItemTypes.NETHER_WART, count));
        };
    }

    public static BlockLootHandler segmentedGroundCover(BlockType type) {
        requireNonNull(type, "type");
        return (block, context) -> List.of(ItemStack.from(
                type.getDefaultState(),
                block.getState().ensureTrait(BlockTraits.GROWTH) + 1
        ));
    }

    public static BlockLootHandler leafLitter() {
        return (block, context) -> Collections.nCopies(
                block.getState().ensureTrait(BlockTraits.GROWTH) + 1,
                ItemStack.from(BlockTypes.LEAF_LITTER.getDefaultState())
        );
    }

    public static BlockLootHandler silkTouchWithUniformBonus(BlockType silkTouchDrop, ItemType normalDrop, int minCount, int maxCount, int limit) {
        requireNonNull(silkTouchDrop, "silkTouchDrop");
        requireNonNull(normalDrop, "normalDrop");
        if (minCount < 1 || maxCount < minCount || limit < maxCount) {
            throw new IllegalArgumentException("Drop counts must satisfy 1 <= minCount <= maxCount <= limit");
        }

        return (block, context) -> {
            if (hasSilkTouch(context)) {
                return List.of(blockItem(silkTouchDrop, 1));
            }

            int count = minCount + context.random().nextInt(maxCount - minCount + 1);
            int fortune = fortuneLevel(context);
            int bonus = context.random().nextInt(fortune + 1);
            int total = (int) Math.min(limit, (long) count + bonus);
            return List.of(ItemStack.from(normalDrop, total));
        };
    }

    public static BlockLootHandler leaves(BlockType leaves, BlockType sapling, boolean dropsApples) {
        return leaves(leaves, requireNonNull(sapling, "sapling"), dropsApples, NORMAL_SAPLING_CHANCES);
    }

    public static BlockLootHandler jungleLeaves(BlockType leaves, BlockType sapling) {
        return leaves(leaves, requireNonNull(sapling, "sapling"), false, JUNGLE_SAPLING_CHANCES);
    }

    public static BlockLootHandler mangroveLeaves(BlockType leaves) {
        return leaves(leaves, null, false, NORMAL_SAPLING_CHANCES);
    }

    private static BlockLootHandler leaves(BlockType leaves, BlockType sapling, boolean dropsApples, float[] saplingChances) {
        requireNonNull(leaves, "leaves");
        return (block, context) -> {
            if (hasShears(context) || hasSilkTouch(context)) {
                return List.of(blockItem(leaves, 1));
            }

            int fortune = fortuneLevel(context);
            List<ItemStack> drops = new ArrayList<>(3);
            if (sapling != null && passesChance(context, saplingChances, fortune)) {
                drops.add(blockItem(sapling, 1));
            }

            if (passesChance(context, STICK_CHANCES, fortune)) {
                drops.add(ItemStack.from(ItemTypes.STICK, context.random().nextInt(1, 3)));
            }

            if (dropsApples && passesChance(context, APPLE_CHANCES, fortune)) {
                drops.add(ItemStack.from(ItemTypes.APPLE));
            }

            return drops;
        };
    }

    private static boolean hasShears(BlockLootContext context) {
        return !context.tool().isEmpty() && context.tool().getType() == ItemTypes.SHEARS;
    }

    private static boolean hasSilkTouch(BlockLootContext context) {
        return context.enchantmentLevel(EnchantmentTypes.SILK_TOUCH) > 0;
    }

    private static int fortuneLevel(BlockLootContext context) {
        return Math.min(context.enchantmentLevel(EnchantmentTypes.FORTUNE), 255);
    }

    private static boolean passesChance(BlockLootContext context, float[] chances, int fortune) {
        return context.random().nextFloat() < chances[Math.min(fortune, chances.length - 1)];
    }

    private static boolean isMature(Block block) {
        return block.requireComponent(BlockComponents.CROP_GROWTH).isMature(block.getState());
    }

    private static int successes(BlockLootContext context, int attempts, float chance) {
        int successes = 0;
        for (int attempt = 0; attempt < attempts; attempt++) {
            if (context.random().nextFloat() < chance) {
                successes++;
            }
        }
        return successes;
    }

    private static ItemStack blockItem(BlockType type, int count) {
        return ItemStack.from(type.getDefaultState()).withCount(count);
    }
}
