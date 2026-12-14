package org.cloudburstmc.server.block.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.block.BlockShearing;
import org.cloudburstmc.server.blockentity.BeeReleaseReason;
import org.cloudburstmc.server.blockentity.BeehiveBlockEntity;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BeehiveBlockHandlers {

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        boolean silk = context.enchantmentLevel(EnchantmentTypes.SILK_TOUCH) > 0;
        if (!silk && block.getState().getType() == BlockTypes.BEE_NEST) {
            return List.of();
        }

        ItemStack item = ItemStack.from(silk ? block.getState() : block.getState().getType().getDefaultState());
        if (silk && block.getLevel().getBlockEntity(block.getPosition()) instanceof BeehiveBlockEntity hive) {
            return List.of(item.toBuilder().setData(ItemDataComponents.BLOCK_ENTITY_DATA, hive.createSnapshot().orElseThrow()).build());
        }

        return List.of(item);
    };

    public static final BlockDestroyHandler ON_DESTROY = (block, context) -> {
        if (context.enchantmentLevel(EnchantmentTypes.SILK_TOUCH) == 0 && block.getLevel().getBlockEntity(block.getPosition()) instanceof BeehiveBlockEntity hive) {
            hive.release(block.getState(), BeeReleaseReason.EMERGENCY, false, context.entity() instanceof Player player ? player : null);
        }

        DefaultBlockHandlers.ON_DESTROY.execute(block, context);
    };

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, _, player, _, _) ->
            state.withTrait(BlockTraits.DIRECTION, player == null ? state.ensureTrait(BlockTraits.DIRECTION) : player.getHorizontalDirection().getOpposite());

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, _, neighbor) -> {
        if (neighbor.getState().is(BlockTags.FIRE) && block.getLevel().getBlockEntity(block.getPosition()) instanceof BeehiveBlockEntity hive) {
            hive.release(block.getState(), BeeReleaseReason.EMERGENCY, false, null);
        }

        return block.getLevel().getBlockState(block.getPosition());
    };

    public static final UseBlockHandler USE = (block, player, _, _, item) -> {
        if (player == null || block.getState().ensureTrait(BlockTraits.HONEY_LEVEL) < 5 || !(block.getLevel().getBlockEntity(block.getPosition()) instanceof BeehiveBlockEntity hive)) {
            return UseResult.PASS;
        }

        boolean shears = item.getType() == ItemTypes.SHEARS;
        boolean bottle = item.getType() == ItemTypes.GLASS_BOTTLE;
        if (!shears && !bottle) {
            return UseResult.PASS;
        }

        int slot = player.getInventory().getSelectedSlot();
        if (!player.getInventory().getItem(slot).equals(item)) {
            return UseResult.PASS;
        }

        List<ItemStack> drops = List.of();
        if (shears) {
            drops = BlockShearing.prepare(block, player, item, List.of(ItemStack.from(ItemTypes.HONEYCOMB, 3)));
            if (drops == null) {
                return UseResult.CONSUME;
            }
        }

        if (hive.isClosed() || block.getLevel().getBlockState(block.getPosition()) != block.getState() || player.getInventory().getSelectedSlot() != slot || !player.getInventory().getItem(slot).equals(item)) {
            return UseResult.CONSUME;
        }

        if (shears) {
            ItemStack damaged = CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.ON_DAMAGE).execute(item, 1, player);
            player.getInventory().setItem(slot, damaged);
            for (ItemStack drop : drops) {
                block.getLevel().dropItem(block.getPosition().toFloat().add(0.5f, 0.5f, 0.5f), drop);
            }

            block.getLevel().playSound(player.getPosition(), SoundTypes.BLOCK_BEEHIVE_SHEAR);
            block.getLevel().sendGameEvent(player, GameEvents.SHEAR, block.getPosition());
        } else {
            giveBottle(player, item, slot);
            block.getLevel().playSound(player.getPosition(), SoundTypes.BOTTLE_FILL);
            block.getLevel().sendGameEvent(player, GameEvents.FLUID_PICKUP, block.getPosition());
        }

        block.set(block.getState().withTrait(BlockTraits.HONEY_LEVEL, 0));
        if (!hive.isSedated()) {
            hive.release(block.getState().withTrait(BlockTraits.HONEY_LEVEL, 0), BeeReleaseReason.EMERGENCY, false, player);
        }

        return UseResult.CONSUME;
    };

    private static void giveBottle(Player player, ItemStack bottles, int slot) {
        ItemStack filled = ItemStack.from(ItemTypes.HONEY_BOTTLE);
        if (!player.isCreative()) {
            if (bottles.getCount() == 1) {
                player.getInventory().setItem(slot, filled);
                return;
            }

            player.getInventory().setItem(slot, bottles.decreaseCount());
        } else if (player.getInventory().contains(filled)) {
            return;
        }

        for (ItemStack overflow : player.getInventory().addItem(filled)) {
            player.getLevel().dropItem(player.getPosition(), overflow);
        }
    }
}
