package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockLootContext;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.PotDecorations;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.DecoratedPotBlockEntity;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DecoratedPotBlockHandlersTest {

    private static final CloudBlockRegistry REGISTRY = BlockTestRegistry.get();
    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);
    private static final PotDecorations SIDES = new PotDecorations(ItemTypes.ANGLER_POTTERY_SHERD, ItemTypes.BRICK,
            ItemTypes.SKULL_POTTERY_SHERD, ItemTypes.HEART_POTTERY_SHERD);

    private static ItemStack silkTouch(ItemStack tool) {
        return tool.toBuilder().setData(ItemDataComponents.ENCHANTMENTS,
                Map.of(EnchantmentTypes.SILK_TOUCH, new Enchantment(EnchantmentTypes.SILK_TOUCH, 1))).build();
    }

    private static BlockTestWorld world(PotDecorations decorations, DecoratedPotBlockEntity[] holder) {
        BlockTestWorld world = new BlockTestWorld(REGISTRY);
        world.setState(POSITION, BlockTypes.DECORATED_POT.getDefaultState());
        DecoratedPotBlockEntity pot = (DecoratedPotBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.DECORATED_POT, POSITION);
        pot.setDecorations(decorations);
        world.setBlockEntity(POSITION, pot);
        holder[0] = pot;
        return world;
    }

    private static List<ItemStack> loot(BlockTestWorld world, ItemStack tool) {
        BlockLootHandler loot = REGISTRY.requireComponent(BlockTypes.DECORATED_POT, BlockComponents.GET_LOOT);
        return loot.execute(world.block(POSITION), new BlockLootContext(tool, null, new Random(0)));
    }

    private static ItemStack decoratedItem() {
        return ItemStack.from(ItemTypes.DECORATED_POT).toBuilder().setData(ItemDataComponents.POT_DECORATIONS, SIDES).build();
    }

    @Test
    void weaponsAndDiggingToolsShatterUnlessSilkTouched() {
        assertTrue(DecoratedPotBlockHandlers.shatters(ItemStack.from(ItemTypes.IRON_SWORD)));
        assertTrue(DecoratedPotBlockHandlers.shatters(ItemStack.from(ItemTypes.WOODEN_SHOVEL)));
        assertTrue(DecoratedPotBlockHandlers.shatters(ItemStack.from(ItemTypes.MACE)));
        assertTrue(DecoratedPotBlockHandlers.shatters(ItemStack.from(ItemTypes.TRIDENT)));
        assertFalse(DecoratedPotBlockHandlers.shatters(ItemStack.EMPTY));
        assertFalse(DecoratedPotBlockHandlers.shatters(ItemStack.from(ItemTypes.STICK)));
        assertFalse(DecoratedPotBlockHandlers.shatters(ItemStack.from(ItemTypes.SHEARS)));
        assertFalse(DecoratedPotBlockHandlers.shatters(silkTouch(ItemStack.from(ItemTypes.DIAMOND_PICKAXE))));
    }

    @Test
    void handBreakDropsThePotWithItsSides() {
        DecoratedPotBlockEntity[] pot = new DecoratedPotBlockEntity[1];
        BlockTestWorld world = world(SIDES, pot);

        assertEquals(List.of(decoratedItem()), loot(world, ItemStack.EMPTY));
        assertEquals(List.of(decoratedItem()), loot(world, silkTouch(ItemStack.from(ItemTypes.DIAMOND_PICKAXE))));
    }

    @Test
    void shatteringDropsLeftBackFrontRight() {
        DecoratedPotBlockEntity[] pot = new DecoratedPotBlockEntity[1];
        BlockTestWorld world = world(SIDES, pot);

        assertEquals(List.of(ItemStack.from(ItemTypes.BRICK), ItemStack.from(ItemTypes.ANGLER_POTTERY_SHERD),
                        ItemStack.from(ItemTypes.HEART_POTTERY_SHERD), ItemStack.from(ItemTypes.SKULL_POTTERY_SHERD)),
                loot(world, ItemStack.from(ItemTypes.STONE_PICKAXE)));
    }

    @Test
    void crackedPotShattersWithoutATool() {
        DecoratedPotBlockEntity[] pot = new DecoratedPotBlockEntity[1];
        BlockTestWorld world = world(PotDecorations.ALL_BRICK, pot);
        pot[0].crack();

        assertEquals(List.of(ItemStack.from(ItemTypes.BRICK), ItemStack.from(ItemTypes.BRICK),
                ItemStack.from(ItemTypes.BRICK), ItemStack.from(ItemTypes.BRICK)), loot(world, ItemStack.EMPTY));
    }

    @Test
    void undecoratedPotDropsAPlainPotOrNothingWhenShattered() {
        DecoratedPotBlockEntity[] pot = new DecoratedPotBlockEntity[1];
        BlockTestWorld world = world(PotDecorations.EMPTY, pot);

        assertEquals(List.of(ItemStack.from(ItemTypes.DECORATED_POT)), loot(world, ItemStack.EMPTY));
        assertEquals(List.of(), loot(world, ItemStack.from(ItemTypes.IRON_AXE)));
    }

    @Test
    void pickBlockKeepsTheSides() {
        DecoratedPotBlockEntity[] pot = new DecoratedPotBlockEntity[1];
        BlockTestWorld world = world(SIDES, pot);

        assertEquals(decoratedItem(), REGISTRY.requireComponent(BlockTypes.DECORATED_POT, BlockComponents.GET_PICK_BLOCK)
                .execute(world.block(POSITION)));
    }
}
