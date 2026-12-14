package org.cloudburstmc.server.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.event.player.PlayerShearBlockEvent;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;

import java.util.List;

/**
 * Validates a shearing interaction before and after plugin callbacks.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BlockShearing {

    public static @Nullable List<ItemStack> prepare(Block block, Player player, ItemStack tool, List<ItemStack> drops) {
        int slot = player.getInventory().getSelectedSlot();
        if (isInvalid(block, player, tool, slot)) {
            return null;
        }

        PlayerShearBlockEvent event = new PlayerShearBlockEvent(player, block, tool, EquipmentSlot.MAIN_HAND, drops);
        block.getLevel().getServer().getEventManager().fire(event);

        return event.cancellation().isCancelled() || isInvalid(block, player, tool, slot) ? null : List.copyOf(event.getDrops());
    }

    private static boolean isInvalid(Block block, Player player, ItemStack tool, int slot) {
        return player.getLevel() != block.getLevel()
                || !player.isAlive()
                || player.getInventory().getSelectedSlot() != slot
                || !player.getInventory().getItem(slot).equals(tool)
                || block.getLevel().getBlockState(block.getPosition()) != block.getState();
    }
}
