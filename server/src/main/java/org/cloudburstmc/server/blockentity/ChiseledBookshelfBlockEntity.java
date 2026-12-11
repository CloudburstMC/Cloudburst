package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.ChiseledBookshelf;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.block.component.ChiseledBookshelfBlockHandlers;
import org.cloudburstmc.server.blockentity.data.CloudChiseledBookshelfData;
import org.cloudburstmc.server.item.ItemStackNbtCodec;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ChiseledBookshelfBlockEntity extends ContainerBlockEntity implements ChiseledBookshelf {

    private static final int SIZE = 6;
    private static final Set<ItemType> BOOKS = Set.of(ItemTypes.BOOK, ItemTypes.ENCHANTED_BOOK, ItemTypes.WRITABLE_BOOK, ItemTypes.WRITTEN_BOOK);

    private final CloudChiseledBookshelfData persistenceState;

    public ChiseledBookshelfBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudChiseledBookshelfData state = new CloudChiseledBookshelfData();
        super(type, chunk, position, state);
        this.persistenceState = state;
        state.setItems(this.bind(new BlockEntityStorage(SIZE, 1)));
    }

    public static boolean isBook(ItemStack item) {
        return BOOKS.contains(item.getType());
    }

    @Override
    protected CloudChiseledBookshelfData data() {
        return this.persistenceState;
    }

    @Override
    protected Inventory items() {
        return data().getItems();
    }

    @Override
    public ItemStack getBook(int slot) {
        return this.getItem(slot);
    }

    @Override
    public void setBook(int slot, ItemStack book) {
        if (book.isEmpty() || isBook(book)) {
            this.setItem(slot, book);
        }
    }

    @Override
    public int getLastInteractedSlot() {
        return data().getLastInteractedSlot() - 1;
    }

    @Override
    public void setLastInteractedSlot(int slot) {
        if (slot < -1 || slot >= SIZE) {
            throw new IllegalArgumentException("Slot must be between -1 and " + (SIZE - 1) + ": " + slot);
        }

        data().setLastInteractedSlot(slot + 1);
        this.setChanged();
        this.queueClientUpdate();
    }

    @Override
    public int getSlot(Vector3f position) {
        Direction facing = this.getBlockState().ensureTrait(BlockTraits.DIRECTION);
        return ChiseledBookshelfBlockHandlers.hitSlot(facing, position, facing);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack item, @Nullable Direction face) {
        return isBook(item) && this.getItem(slot).isEmpty();
    }

    @Override
    public boolean canTakeItem(Inventory into, int slot, ItemStack item, Direction face) {
        for (int index = 0; index < into.size(); index++) {
            ItemStack other = into.getItem(index);
            if (other.isEmpty() || other.isStackableWith(item) && other.getCount() + item.getCount() <= into.getMaxStackSize(index)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public void transferChanged() {
        this.setChanged();
    }

    @Override
    protected void slotChanged(int slot) {
        this.setDirty();
        if (this.isLoading() || this.isClosed()) {
            return;
        }

        BlockState state = this.getBlockState();
        if (state.getType() != BlockTypes.CHISELED_BOOKSHELF) {
            return;
        }

        data().setLastInteractedSlot(slot + 1);
        int books = 0;
        for (int index = 0; index < SIZE; index++) {
            if (!this.getItem(index).isEmpty()) {
                books |= 1 << index;
            }
        }

        BlockState updated = state.withTrait(BlockTraits.BOOKS_STORED, books);
        this.getLevel().setBlockState(this.getPosition(), updated);
        this.queueClientUpdate();
        this.getLevel().sendGameEvent(GameEvents.BLOCK_CHANGE, this.getPosition(), GameEventContext.of(updated));
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        List<NbtMap> items = new ArrayList<>(SIZE);
        boolean any = false;
        for (int slot = 0; slot < SIZE; slot++) {
            ItemStack book = this.getItem(slot);
            any |= !book.isEmpty();
            items.add(ItemStackNbtCodec.serializeItem(book));
        }

        if (any) {
            tag.putList("Items", NbtType.COMPOUND, items);
            tag.putInt("LastInteractedSlot", data().getLastInteractedSlot());
        }
    }

    @Override
    public void onBreak() {
        for (ItemStack content : this.getInventoryStorage().getContents()) {
            this.dropItemOnBreak(content);
        }
        this.getInventoryStorage().clear();
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }
}
