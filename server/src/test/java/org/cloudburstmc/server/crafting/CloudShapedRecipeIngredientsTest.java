package org.cloudburstmc.server.crafting;

import io.netty.util.collection.CharObjectHashMap;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CloudShapedRecipeIngredientsTest {

    private final ItemStack stone = ItemStack.from(ItemTypes.STONE);
    private final ItemStack dirt = ItemStack.from(ItemTypes.DIRT);

    @Test
    void emitsOccupiedSlotsInRowOrderWithRepeatedSymbols() {
        CharObjectHashMap<ItemStack> ingredients = new CharObjectHashMap<>();
        ingredients.put('A', stone);
        ingredients.put('B', dirt);
        ingredients.put('E', ItemStack.EMPTY);
        CloudShapedRecipe recipe = recipe(new String[]{"A B", "EAA"}, ingredients);
        List<ItemStack> actual = recipe.getIngredientList();
        assertEquals(List.of(stone, dirt, stone, stone), actual);
        assertSame(stone, actual.get(0));
        assertSame(stone, actual.get(3));
    }

    @Test
    void returnsFreshMutableListsAndObservesIngredientReplacement() {
        CharObjectHashMap<ItemStack> ingredients = new CharObjectHashMap<>();
        ingredients.put('A', stone);
        CloudShapedRecipe recipe = recipe(new String[]{"AA"}, ingredients);
        List<ItemStack> original = recipe.getIngredientList();
        original.clear();
        assertEquals(List.of(stone, stone), recipe.getIngredientList());
        recipe.setIngredient('A', dirt);
        assertEquals(List.of(dirt, dirt), recipe.getIngredientList());
        recipe.setIngredient('A', ItemStack.EMPTY);
        assertTrue(recipe.getIngredientList().isEmpty());
    }

    @Test
    void explicitSpaceMappingRetainsExistingSlotBehavior() {
        CharObjectHashMap<ItemStack> ingredients = new CharObjectHashMap<>();
        ingredients.put('A', stone);
        ingredients.put(' ', dirt);
        assertEquals(List.of(stone, dirt), recipe(new String[]{"A "}, ingredients).getIngredientList());
        assertTrue(recipe(new String[]{" "}, new CharObjectHashMap<>()).getIngredientList().isEmpty());
    }

    private CloudShapedRecipe recipe(String[] shape, CharObjectHashMap<ItemStack> ingredients) {
        return new CloudShapedRecipe(Identifier.parse("test:ingredient_order"), 0, stone, shape,
                ingredients, List.of(), Identifier.parse("minecraft:crafting_table"));
    }
}
