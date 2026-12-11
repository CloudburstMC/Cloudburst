package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompositeSlotStorageTest {

    @Test
    void mapsUnequalChildrenAndSkipsEmptyChildren() {
        SlotStorage first = new ArraySlotStorage(2);
        SlotStorage second = new ArraySlotStorage(3);
        SlotStorage storage = new CompositeSlotStorage(
                new ArraySlotStorage(0), first, new ArraySlotStorage(0), second, new ArraySlotStorage(0));
        ItemStack stone = ItemStack.from(ItemTypes.STONE);
        ItemStack dirt = ItemStack.from(ItemTypes.DIRT);

        storage.set(1, stone);
        storage.set(2, dirt);
        second.set(2, stone);

        assertEquals(5, storage.size());
        assertSame(stone, first.get(1));
        assertSame(dirt, second.get(0));
        assertSame(stone, storage.get(4));
        assertArrayEquals(new ItemStack[]{ItemStack.EMPTY, stone, dirt, ItemStack.EMPTY, stone}, storage.getContents());
    }

    @Test
    void supportsNestedComposition() {
        SlotStorage first = new ArraySlotStorage(2);
        SlotStorage second = new ArraySlotStorage(1);
        SlotStorage storage = new CompositeSlotStorage(
                new CompositeSlotStorage(first, second), new ArraySlotStorage(1));
        ItemStack item = ItemStack.from(ItemTypes.STONE);

        storage.set(2, item);

        assertEquals(4, storage.size());
        assertSame(item, second.get(0));
        assertSame(item, storage.get(2));
    }

    @Test
    void copiesTheChildArray() {
        SlotStorage first = new ArraySlotStorage(1);
        SlotStorage[] children = {first};
        SlotStorage storage = new CompositeSlotStorage(children);
        children[0] = new ArraySlotStorage(2);
        ItemStack item = ItemStack.from(ItemTypes.STONE);

        storage.set(0, item);

        assertEquals(1, storage.size());
        assertSame(item, first.get(0));
    }

    @Test
    void returnsSnapshotsWithoutExposingChildSlots() {
        SlotStorage first = new ArraySlotStorage(1);
        SlotStorage second = new ArraySlotStorage(1);
        SlotStorage storage = new CompositeSlotStorage(first, second);
        ItemStack item = ItemStack.from(ItemTypes.STONE);
        first.set(0, item);

        ItemStack[] contents = storage.getContents();
        contents[0] = null;
        contents[1] = item;

        assertSame(item, storage.get(0));
        assertSame(ItemStack.EMPTY, storage.get(1));
    }

    @Test
    void rejectsNullWritesWithoutChangingTheChild() {
        SlotStorage child = new ArraySlotStorage(1);
        SlotStorage storage = new CompositeSlotStorage(child);

        assertThrows(NullPointerException.class, () -> storage.set(0, null));
        assertSame(ItemStack.EMPTY, child.get(0));
    }

    @Test
    void rejectsSlotsOutsideTheCombinedStorage() {
        SlotStorage storage = new CompositeSlotStorage(new ArraySlotStorage(1), new ArraySlotStorage(2));

        assertThrows(IndexOutOfBoundsException.class, () -> storage.get(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.get(3));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.set(-1, ItemStack.EMPTY));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.set(3, ItemStack.EMPTY));
    }

    @Test
    void allowsEmptyChildrenButRequiresAChild() {
        SlotStorage storage = new CompositeSlotStorage(new ArraySlotStorage(0), new ArraySlotStorage(0));

        assertEquals(0, storage.size());
        assertEquals(0, storage.getContents().length);
        assertThrows(IndexOutOfBoundsException.class, () -> storage.get(0));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.set(0, ItemStack.EMPTY));
        assertThrows(IllegalArgumentException.class, CompositeSlotStorage::new);
        assertThrows(NullPointerException.class, () -> new CompositeSlotStorage((SlotStorage[]) null));
        assertThrows(NullPointerException.class, () -> new CompositeSlotStorage(new SlotStorage[]{null}));
    }

    @Test
    void rejectsCombinedSizesThatOverflowSlotIndices() {
        SlotStorage storage = new ArraySlotStorage(1);
        for (int level = 0; level < 30; level++) {
            storage = new CompositeSlotStorage(storage, storage);
        }

        SlotStorage largest = storage;
        assertEquals(1 << 30, largest.size());
        assertThrows(IllegalArgumentException.class, () -> new CompositeSlotStorage(largest, largest));
    }
}
