package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.AnalogOutputHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.blockentity.ChiseledBookshelfBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class ChiseledBookshelfBlockHandlers {

    private static final int ROWS = 2;
    private static final int COLUMNS = 3;
    private static final float PIXELS = 16f;

    public static final UseBlockHandler USE = (block, player, face, clickPosition, item) -> {
        if (player == null || !(block.getLevel().getBlockEntity(block.getPosition()) instanceof ChiseledBookshelfBlockEntity bookshelf)) {
            return UseResult.PASS;
        }

        BlockState state = block.getState();
        int slot = hitSlot(face, clickPosition, state.ensureTrait(BlockTraits.DIRECTION));
        if (slot < 0) {
            return UseResult.PASS;
        }

        boolean occupied = (state.ensureTrait(BlockTraits.BOOKS_STORED) & 1 << slot) != 0;
        if (ChiseledBookshelfBlockEntity.isBook(item) && !occupied) {
            addBook(block.getLevel(), block.getPosition(), player, bookshelf, item, slot);
            return UseResult.CONSUME;
        }

        if (occupied) {
            removeBook(block.getLevel(), block.getPosition(), player, bookshelf, slot);
        }

        return UseResult.CONSUME;
    };

    public static final AnalogOutputHandler ANALOG_OUTPUT = (block, direction) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof ChiseledBookshelfBlockEntity bookshelf
                    ? bookshelf.getLastInteractedSlot() + 1 : 0;

    private static void addBook(Level level, Vector3i position, Player player, ChiseledBookshelfBlockEntity bookshelf, ItemStack item, int slot) {
        if (!player.isCreative()) {
            player.getInventory().setSelectedItem(item.decreaseCount());
        }

        playSound(level, position, item.getType() == ItemTypes.ENCHANTED_BOOK ? SoundEvent.INSERT_ENCHANTED : SoundEvent.INSERT);
        bookshelf.setBook(slot, item.withCount(1));
    }

    private static void removeBook(Level level, Vector3i position, Player player, ChiseledBookshelfBlockEntity bookshelf, int slot) {
        ItemStack book = bookshelf.getBook(slot);
        playSound(level, position, book.getType() == ItemTypes.ENCHANTED_BOOK ? SoundEvent.PICKUP_ENCHANTED : SoundEvent.PICKUP);
        bookshelf.setBook(slot, ItemStack.EMPTY);
        for (ItemStack remaining : player.getInventory().addItem(book)) {
            level.dropItem(player.getPosition(), remaining);
        }

        level.sendGameEvent(player, GameEvents.BLOCK_CHANGE, position);
    }

    private static void playSound(Level level, Vector3i position, SoundEvent sound) {
        ((CloudLevel) level).addLevelSoundEvent(position, sound, BlockPalette.INSTANCE.network().getDefinition(level.getBlockState(position)).getRuntimeId());
    }

    public static int hitSlot(Direction face, Vector3f clickPosition, Direction facing) {
        if (face != facing) {
            return -1;
        }

        float x = switch (face) {
            case NORTH -> 1f - clickPosition.getX();
            case SOUTH -> clickPosition.getX();
            case WEST -> clickPosition.getZ();
            case EAST -> 1f - clickPosition.getZ();
            default -> -1f;
        };

        if (x < 0f) {
            return -1;
        }

        return section(x, COLUMNS) + section(1f - clickPosition.getY(), ROWS) * COLUMNS;
    }

    private static int section(float coordinate, int sections) {
        return Math.clamp((int) Math.floor(coordinate * PIXELS / (PIXELS / sections)), 0, sections - 1);
    }
}
