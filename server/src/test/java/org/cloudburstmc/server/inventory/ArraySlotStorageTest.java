package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArraySlotStorageTest {

    @Test
    void initializesEverySlotWithAnEmptyStack() {
        SlotStorage storage = new ArraySlotStorage(3);

        assertEquals(3, storage.size());
        for (int slot = 0; slot < storage.size(); slot++) {
            assertSame(ItemStack.EMPTY, storage.get(slot));
        }
    }

    @Test
    void allowsEmptyStorageButRejectsNegativeSizes() {
        SlotStorage storage = new ArraySlotStorage(0);

        assertEquals(0, storage.size());
        assertEquals(0, storage.getContents().length);
        assertThrows(IllegalArgumentException.class, () -> new ArraySlotStorage(-1));
    }

    @Test
    void rejectsNullWithoutChangingTheSlot() {
        SlotStorage storage = new ArraySlotStorage(1);
        ItemStack item = ItemStack.from(ItemTypes.STONE);
        storage.set(0, item);

        assertThrows(NullPointerException.class, () -> storage.set(0, null));
        assertSame(item, storage.get(0));
    }

    @Test
    void rejectsSlotsOutsideTheStorage() {
        SlotStorage storage = new ArraySlotStorage(2);

        assertThrows(IndexOutOfBoundsException.class, () -> storage.get(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.get(2));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.set(-1, ItemStack.EMPTY));
        assertThrows(IndexOutOfBoundsException.class, () -> storage.set(2, ItemStack.EMPTY));
    }

    @Test
    void returnsIndependentSnapshots() {
        SlotStorage storage = new ArraySlotStorage(1);
        ItemStack item = ItemStack.from(ItemTypes.STONE);
        storage.set(0, item);

        ItemStack[] contents = storage.getContents();
        assertSame(item, contents[0]);
        assertNotSame(contents, storage.getContents());

        contents[0] = null;
        assertSame(item, storage.get(0));

        storage.set(0, ItemStack.EMPTY);
        assertSame(ItemStack.EMPTY, storage.get(0));
    }
}
