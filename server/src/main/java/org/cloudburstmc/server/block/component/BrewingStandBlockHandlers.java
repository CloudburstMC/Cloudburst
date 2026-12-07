package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.blockentity.BrewingStandBlockEntity;

import java.util.List;

@UtilityClass
public class BrewingStandBlockHandlers {

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        List<ItemStack> drops = DefaultBlockHandlers.GET_LOOT.execute(block, context);
        if (block.getLevel().getBlockEntity(block.getPosition()) instanceof BrewingStandBlockEntity stand) {
            String name = stand.getCustomName();
            if (name != null) {
                return drops.stream().map(item -> item.toBuilder()
                        .setData(ItemDataComponents.CUSTOM_NAME, name).build()).toList();
            }
        }
        return drops;
    };
}
