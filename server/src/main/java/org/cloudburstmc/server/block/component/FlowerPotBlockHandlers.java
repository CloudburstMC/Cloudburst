package org.cloudburstmc.server.block.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.block.component.PickBlockHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.blockentity.FlowerPot;
import org.cloudburstmc.api.event.player.PlayerFlowerPotManipulateEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Direction;

import java.util.List;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FlowerPotBlockHandlers {

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        Block below = block.getSide(Direction.DOWN);
        return !below.getState().is(BlockTags.TRAPDOOR) && below.isFaceSturdy(Direction.UP, SupportType.CENTER);
    };

    public static final UseBlockHandler USE = (block, player, face, _, held) -> {
        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof FlowerPot pot)) {
            return UseResult.PASS;
        }

        BlockState contents = pot.getPlant();
        boolean placing = contents == BlockStates.AIR;
        BlockState next = BlockStates.AIR;
        ItemStack plantItem;

        if (placing) {
            BlockState heldBlock = held.getBlockState().orElse(BlockStates.AIR);
            if (!heldBlock.is(BlockTags.POTTABLE_PLANTS)) {
                return UseResult.PASS;
            }
            next = heldBlock.getType().getDefaultState();
            plantItem = held.withCount(1);
        } else {
            if (!held.isEmpty()) {
                return UseResult.PASS;
            }
            plantItem = ItemStack.from(contents);
        }

        PlayerFlowerPotManipulateEvent event = new PlayerFlowerPotManipulateEvent(player, block, plantItem, placing);
        player.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled() || !player.getInventory().getSelectedItem().equals(held)
                || block.getLevel().getBlockState(block.getPosition()).getType() != BlockTypes.FLOWER_POT
                || block.getLevel().getBlockEntity(block.getPosition()) != pot
                || pot.isClosed() || pot.getPlant() != contents) {
            return UseResult.CONSUME;
        }

        pot.setPlant(next);

        if (placing) {
            if (!player.isCreative()) {
                player.getInventory().setSelectedItem(held.decreaseCount());
            }
        } else {
            for (ItemStack remaining : player.getInventory().addItem(plantItem)) {
                block.getLevel().dropItem(player.getPosition(), remaining);
            }
        }

        return UseResult.CONSUME;
    };

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        ItemStack pot = ItemStack.from(ItemTypes.FLOWER_POT);
        ItemStack plant = getPlantItem(block);
        return plant.isEmpty() ? List.of(pot) : List.of(pot, plant);
    };

    public static final PickBlockHandler GET_PICK_BLOCK = block -> {
        ItemStack plant = getPlantItem(block);
        return plant.isEmpty() ? ItemStack.from(ItemTypes.FLOWER_POT) : plant;
    };

    private static ItemStack getPlantItem(Block block) {
        if (block.getLevel().getBlockEntity(block.getPosition()) instanceof FlowerPot pot && pot.getPlant() != BlockStates.AIR) {
            return ItemStack.from(pot.getPlant());
        }
        return ItemStack.EMPTY;
    }
}
