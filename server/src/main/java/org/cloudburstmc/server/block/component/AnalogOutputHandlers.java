package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.AnalogOutputHandler;
import org.cloudburstmc.api.block.component.BooleanBlockStateHandler;
import org.cloudburstmc.api.blockentity.Jukebox;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.data.Bucket;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.server.blockentity.ChestBlockEntity;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.blockentity.CrafterBlockEntity;
import org.cloudburstmc.server.blockentity.LecternBlockEntity;
import org.cloudburstmc.server.registry.CloudItemRegistry;

/**
 * Analog outputs that comparators read from the blocks behind them.
 */
@UtilityClass
public class AnalogOutputHandlers {

    private static final int FULL_CAKE_SIGNAL = 14;
    private static final int LAVA_CAULDRON_SIGNAL = 3;

    public static final BooleanBlockStateHandler HAS_OUTPUT = state -> true;

    public static final AnalogOutputHandler CONTAINER = (block, direction) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof ContainerBlockEntity container
                    ? containerSignal(container.getInventoryStorage()) : 0;

    public static final AnalogOutputHandler CHEST = (block, direction) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof ChestBlockEntity chest && !chest.isBlocked()
                    ? containerSignal(chest.getInventoryStorage()) : 0;

    public static final AnalogOutputHandler CRAFTER = (block, direction) -> {
        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof CrafterBlockEntity crafter)) {
            return 0;
        }

        int count = 0;
        for (int slot = 0; slot < crafter.size(); slot++) {
            if (!crafter.getItem(slot).isEmpty() || crafter.isSlotDisabled(slot)) {
                count++;
            }
        }

        return count;
    };

    public static final AnalogOutputHandler CAKE = (block, direction) ->
            (7 - block.getState().ensureTrait(BlockTraits.BITE_COUNTER)) * 2;

    public static final AnalogOutputHandler CANDLE_CAKE = (block, direction) -> FULL_CAKE_SIGNAL;

    public static final AnalogOutputHandler COMPOSTER = (block, direction) ->
            block.getState().ensureTrait(BlockTraits.COMPOSTER_FILL_LEVEL);

    public static final AnalogOutputHandler BEEHIVE = (block, direction) ->
            block.getState().ensureTrait(BlockTraits.HONEY_LEVEL);

    public static final AnalogOutputHandler END_PORTAL_FRAME = (block, direction) ->
            block.getState().ensureTrait(BlockTraits.HAS_END_PORTAL_EYE) ? SignalGetter.MAX_SIGNAL : 0;

    public static final AnalogOutputHandler RESPAWN_ANCHOR = (block, direction) ->
            (int) Math.floor(block.getState().ensureTrait(BlockTraits.RESPAWN_ANCHOR_CHARGE) / 4f * SignalGetter.MAX_SIGNAL);

    public static final AnalogOutputHandler COPPER_BULB = (block, direction) ->
            block.getState().ensureTrait(BlockTraits.IS_LIT) ? SignalGetter.MAX_SIGNAL : 0;

    public static final BooleanBlockStateHandler CAULDRON_HAS_OUTPUT = state -> state.ensureTrait(BlockTraits.FILL_LEVEL) > 0;

    public static final AnalogOutputHandler CAULDRON = (block, direction) -> {
        int fill = block.getState().ensureTrait(BlockTraits.FILL_LEVEL);
        if (fill == 0) {
            return 0;
        }

        if (block.getState().ensureTrait(BlockTraits.CAULDRON_TYPE) == Bucket.LAVA) {
            return LAVA_CAULDRON_SIGNAL;
        }

        return fill <= 3 ? 1 : fill <= 5 ? 2 : 3;
    };

    public static final AnalogOutputHandler JUKEBOX = (block, direction) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof Jukebox jukebox ? jukebox.getComparatorOutput() : 0;

    public static final AnalogOutputHandler LECTERN = (block, direction) -> {
        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof LecternBlockEntity lectern) || !lectern.hasBook()) {
            return 0;
        }

        int pageCount = lectern.lastPage() + 1;
        float progress = pageCount > 1 ? lectern.getPage() / (pageCount - 1f) : 1f;
        return (int) Math.floor(progress * 14f) + 1;
    };

    public static int containerSignal(Inventory inventory) {
        float total = 0f;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (!item.isEmpty()) {
                int itemLimit = CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_MAX_STACK_SIZE).execute(item);
                total += (float) item.getCount() / Math.min(inventory.getMaxStackSize(slot), itemLimit);
            }
        }

        total /= inventory.size();
        return (int) Math.floor(total * 14f) + (total > 0f ? 1 : 0);
    }
}
