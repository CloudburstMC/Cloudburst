package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.event.player.PlayerInsertLecternBookEvent;
import org.cloudburstmc.api.event.player.PlayerTakeLecternBookEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.blockentity.LecternBlockEntity;
import org.cloudburstmc.server.container.screen.CloudLecternContainerScreen;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.player.CloudPlayer;

@UtilityClass
public class LecternBlockHandlers {

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        if (!(player instanceof CloudPlayer cloudPlayer)) {
            return UseResult.PASS;
        }

        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof LecternBlockEntity lectern)) {
            return UseResult.PASS;
        }

        if (lectern.hasBook()) {
            cloudPlayer.getInventoryManager().openScreen(new CloudLecternContainerScreen(cloudPlayer, lectern));
            return UseResult.CONSUME;
        }

        if (!LecternBlockEntity.isBook(item)) {
            return UseResult.PASS;
        }

        PlayerInsertLecternBookEvent event = new PlayerInsertLecternBookEvent(cloudPlayer, lectern, item.withCount(1));
        cloudPlayer.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled() || lectern.isClosed() || lectern.hasBook() || !item.equals(cloudPlayer.getInventory().getSelectedItem()) || !LecternBlockEntity.isBook(event.getBook())) {
            return UseResult.CONSUME;
        }

        if (!cloudPlayer.isCreative()) {
            cloudPlayer.getInventory().setSelectedItem(item.decreaseCount());
        }

        lectern.setBook(event.getBook());
        lectern.getLevel().addLevelSoundEvent(block.getPosition(), SoundEvent.LECTERN_BOOK_PLACE);

        return UseResult.CONSUME;
    };

    public static final AttackBlockHandler ATTACK = (block, player, direction) -> {
        if (!(player instanceof CloudPlayer cloudPlayer)
                || !cloudPlayer.canInteractWithBlock(block.getPosition())
                || !(block.getLevel().getBlockEntity(block.getPosition()) instanceof LecternBlockEntity lectern)
                || !lectern.hasBook()) {
            return false;
        }

        ItemStack book = lectern.getBook();
        PlayerTakeLecternBookEvent event = new PlayerTakeLecternBookEvent(cloudPlayer, lectern, book);
        cloudPlayer.getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled() && !lectern.isClosed() && book.equals(lectern.getBook())) {
            lectern.setBook(ItemStack.EMPTY);
            if (!event.getBook().isEmpty()) {
                lectern.getLevel().dropItem(lectern.getPosition().toFloat().add(0.5f, 1, 0.5f),
                        event.getBook(), null, false, 10);
            }
        }

        return true;
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
        if (block.getState().ensureTrait(BlockTraits.IS_POWERED)) {
            updateBelow(block);
        }
    };

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            block.getState().ensureTrait(BlockTraits.IS_POWERED) ? SignalGetter.MAX_SIGNAL : 0;

    public static final RedstoneSignalHandler GET_DIRECT_REDSTONE_SIGNAL = (block, direction) ->
            direction == Direction.UP ? GET_REDSTONE_SIGNAL.execute(block, direction) : 0;

    public static final TickBlockHandler ON_TICK = (block, random) -> changePowered(block, false);

    public static void pulse(Block block) {
        changePowered(block, true);
        block.getLevel().scheduleUpdate(block.getPosition(), block.getState().getType(), 2);
    }

    private static void changePowered(Block block, boolean powered) {
        if (block.getState().ensureTrait(BlockTraits.IS_POWERED) != powered && !RedstoneEvents.callBinaryRedstoneChange(block, powered)) {
            return;
        }

        block.getLevel().setBlockState(block.getPosition(), block.getState().withTrait(BlockTraits.IS_POWERED, powered), BlockUpdateFlags.DEFAULT);
        updateBelow(block);
    }

    private static void updateBelow(Block block) {
        block.getLevel().updateNeighborsAt(Direction.DOWN.relative(block.getPosition()), block.getState().getType());
    }
}
