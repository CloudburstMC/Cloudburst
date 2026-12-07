package org.cloudburstmc.server.crafting;

import org.cloudburstmc.api.crafting.CraftingRecipe;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.Identifiers;

import java.util.List;

public class CloudSpecialRecipe extends CloudComplexRecipe implements CraftingRecipe {

    private final SpecialRecipeKind kind;

    public CloudSpecialRecipe(Identifier id, SpecialRecipeKind kind) {
        super(id, kind.uuid());
        this.kind = kind;
    }

    public SpecialRecipeKind kind() {
        return this.kind;
    }

    @Override
    public Identifier getBlock() {
        return Identifiers.CRAFTING_TABLE;
    }

    @Override
    public boolean requiresCraftingTable() {
        return this.kind == SpecialRecipeKind.MAP_EXTENDING;
    }

    @Override
    public List<ItemStack> getExtraResults() {
        return List.of();
    }

    @Override
    public List<ItemStack> getAllResults() {
        return List.of();
    }

    @Override
    public int getPriority() {
        return 0;
    }
}
