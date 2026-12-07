package org.cloudburstmc.server.crafting;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.crafting.DecoratedPotRecipe;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.PotDecorations;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.Identifiers;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Shapes four bricks or sherds in a diamond into a decorated pot. The top slot becomes the back,
 * the middle row gives the left and right sides, and the bottom slot becomes the front.
 */
public class CloudDecoratedPotRecipe extends CloudComplexRecipe implements DecoratedPotRecipe {

    /**
     * The id clients know this recipe by.
     */
    public static final UUID RECIPE_UUID = UUID.fromString("685a742a-c42e-4a4e-88ea-5eb83fc98e5b");

    private static final int GRID_SIZE = 3;
    private static final int SIDE_COUNT = 4;

    private static final Set<ItemType> SIDES = Set.of(
            ItemTypes.BRICK,
            ItemTypes.ANGLER_POTTERY_SHERD,
            ItemTypes.ARCHER_POTTERY_SHERD,
            ItemTypes.ARMS_UP_POTTERY_SHERD,
            ItemTypes.BLADE_POTTERY_SHERD,
            ItemTypes.BREWER_POTTERY_SHERD,
            ItemTypes.BURN_POTTERY_SHERD,
            ItemTypes.DANGER_POTTERY_SHERD,
            ItemTypes.EXPLORER_POTTERY_SHERD,
            ItemTypes.FLOW_POTTERY_SHERD,
            ItemTypes.FRIEND_POTTERY_SHERD,
            ItemTypes.GUSTER_POTTERY_SHERD,
            ItemTypes.HEART_POTTERY_SHERD,
            ItemTypes.HEARTBREAK_POTTERY_SHERD,
            ItemTypes.HOWL_POTTERY_SHERD,
            ItemTypes.MINER_POTTERY_SHERD,
            ItemTypes.MOURNER_POTTERY_SHERD,
            ItemTypes.PLENTY_POTTERY_SHERD,
            ItemTypes.PRIZE_POTTERY_SHERD,
            ItemTypes.SCRAPE_POTTERY_SHERD,
            ItemTypes.SHEAF_POTTERY_SHERD,
            ItemTypes.SHELTER_POTTERY_SHERD,
            ItemTypes.SKULL_POTTERY_SHERD,
            ItemTypes.SNORT_POTTERY_SHERD
    );

    public CloudDecoratedPotRecipe(Identifier id) {
        super(id, RECIPE_UUID);
    }

    /**
     * Returns whether an item type may form one side of a pot.
     *
     * @param type the item type to test
     * @return whether the type is a brick or a pottery sherd
     */
    public static boolean isSideType(ItemType type) {
        return SIDES.contains(type);
    }

    @Override
    public boolean isSide(ItemStack item) {
        return !item.isEmpty() && isSideType(item.getType());
    }

    @Override
    public @Nullable ItemStack assemble(ItemStack[][] grid) {
        if (grid.length != GRID_SIZE) {
            return null;
        }

        int count = 0;
        for (ItemStack[] row : grid) {
            if (row.length != GRID_SIZE) {
                return null;
            }

            for (ItemStack stack : row) {
                if (!stack.isEmpty()) {
                    count++;
                }
            }
        }

        ItemStack back = grid[0][1];
        ItemStack left = grid[1][0];
        ItemStack right = grid[1][2];
        ItemStack front = grid[2][1];
        boolean diamond = this.isSide(back) && this.isSide(left) && this.isSide(right) && this.isSide(front);
        if (count == SIDE_COUNT && diamond) {
            PotDecorations decorations = new PotDecorations(back.getType(), left.getType(), right.getType(), front.getType());
            return ItemStack.from(ItemTypes.DECORATED_POT).toBuilder()
                    .setData(ItemDataComponents.POT_DECORATIONS, decorations)
                    .build();
        }
        return null;
    }

    @Override
    public ItemStack getResult() {
        return ItemStack.from(ItemTypes.DECORATED_POT);
    }

    @Override
    public Identifier getBlock() {
        return Identifiers.CRAFTING_TABLE;
    }

    @Override
    public boolean requiresCraftingTable() {
        return true;
    }

    @Override
    public List<? extends ItemStack> getExtraResults() {
        return List.of();
    }

    @Override
    public List<? extends ItemStack> getAllResults() {
        return List.of(this.getResult());
    }

    @Override
    public int getPriority() {
        return 0;
    }
}
