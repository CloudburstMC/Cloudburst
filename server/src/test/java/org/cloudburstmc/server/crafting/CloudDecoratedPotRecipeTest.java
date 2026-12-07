package org.cloudburstmc.server.crafting;

import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.PotDecorations;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.blockentity.DecoratedPotBlockEntity;
import org.cloudburstmc.server.item.ItemStackNbtCodec;
import org.cloudburstmc.server.registry.CloudRecipeRegistry;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CloudDecoratedPotRecipeTest {

    private static final CloudDecoratedPotRecipe RECIPE = new CloudDecoratedPotRecipe(Identifier.parse("decorated_pot"));

    private static ItemStack[][] diamond(ItemType back, ItemType left, ItemType right, ItemType front) {
        ItemStack empty = ItemStack.EMPTY;
        return new ItemStack[][]{
                {empty, ItemStack.from(back), empty},
                {ItemStack.from(left), empty, ItemStack.from(right)},
                {empty, ItemStack.from(front), empty}
        };
    }

    @Test
    void diamondSlotsBecomeBackLeftRightAndFront() {
        ItemStack pot = RECIPE.assemble(diamond(ItemTypes.ANGLER_POTTERY_SHERD, ItemTypes.BRICK,
                ItemTypes.SKULL_POTTERY_SHERD, ItemTypes.HEART_POTTERY_SHERD));

        assertNotNull(pot);
        assertEquals(ItemTypes.DECORATED_POT, pot.getType());
        assertEquals(new PotDecorations(ItemTypes.ANGLER_POTTERY_SHERD, ItemTypes.BRICK,
                ItemTypes.SKULL_POTTERY_SHERD, ItemTypes.HEART_POTTERY_SHERD), pot.get(ItemDataComponents.POT_DECORATIONS));
    }

    @Test
    void fourBricksMakeAPlainPot() {
        ItemStack pot = RECIPE.assemble(diamond(ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK));

        assertNotNull(pot);
        assertEquals(PotDecorations.ALL_BRICK, pot.get(ItemDataComponents.POT_DECORATIONS));
    }

    @Test
    void rejectsOtherItemsAndExtraItems() {
        assertNull(RECIPE.assemble(diamond(ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.NETHER_BRICK, ItemTypes.BRICK)));

        ItemStack[][] extra = diamond(ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK);
        extra[1][1] = ItemStack.from(ItemTypes.BRICK);
        assertNull(RECIPE.assemble(extra));

        ItemStack[][] missing = diamond(ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK, ItemTypes.BRICK);
        missing[2][1] = ItemStack.EMPTY;
        assertNull(RECIPE.assemble(missing));
    }

    @Test
    void registryAssemblesTheDecoratedPotFromTheGrid() {
        CloudRecipeRegistry.CraftingMatch match = CloudRecipeRegistry.get().matchCraftingGrid(
                diamond(ItemTypes.BRICK, ItemTypes.FLOW_POTTERY_SHERD, ItemTypes.BRICK, ItemTypes.BRICK), id -> null);

        assertNotNull(match);
        assertInstanceOf(CloudDecoratedPotRecipe.class, match.recipe());
        assertEquals(ItemTypes.DECORATED_POT, match.assembly().result().getType());
    }

    @Test
    void itemTagListsSidesInStoredOrder() {
        ItemStack pot = RECIPE.assemble(diamond(ItemTypes.ARCHER_POTTERY_SHERD, ItemTypes.BRICK,
                ItemTypes.PRIZE_POTTERY_SHERD, ItemTypes.MINER_POTTERY_SHERD));
        assertNotNull(pot);

        NbtMap item = ItemStackNbtCodec.serializeItem(pot);
        assertEquals(List.of("minecraft:archer_pottery_sherd", "minecraft:brick", "minecraft:prize_pottery_sherd",
                "minecraft:miner_pottery_sherd"), item.getCompound("tag").getList("sherds", NbtType.STRING));
        assertEquals(pot.get(ItemDataComponents.POT_DECORATIONS), ItemStackNbtCodec.deserializeItem(item).get(ItemDataComponents.POT_DECORATIONS));
    }

    @Test
    void placedPotShowsTheItemSides() {
        ItemStack pot = RECIPE.assemble(diamond(ItemTypes.ARCHER_POTTERY_SHERD, ItemTypes.BRICK,
                ItemTypes.PRIZE_POTTERY_SHERD, ItemTypes.MINER_POTTERY_SHERD));
        assertNotNull(pot);
        DecoratedPotBlockEntity entity = (DecoratedPotBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.DECORATED_POT,
                Vector3i.from(1, 64, 1));

        entity.applyPlacementItem(pot);

        assertEquals(pot.get(ItemDataComponents.POT_DECORATIONS), entity.getDecorations());
        assertEquals(List.of("minecraft:archer_pottery_sherd", "minecraft:brick", "minecraft:prize_pottery_sherd",
                "minecraft:miner_pottery_sherd"), entity.getClientTag().getList("sherds", NbtType.STRING));
    }
}
