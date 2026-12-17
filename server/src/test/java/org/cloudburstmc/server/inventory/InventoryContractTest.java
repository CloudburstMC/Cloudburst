package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InventoryContractTest {

    @Test
    void cloudInventorySlotOperations() {
        Inventory inventory = new CloudInventory(3);
        inventory.setItem(0, ItemStack.from(ItemTypes.DIRT, 32));

        ItemStack[] leftover = inventory.addItem(ItemStack.from(ItemTypes.DIRT, 40));

        assertEquals(0, leftover.length);
        assertEquals(64, inventory.getItem(0).getCount());
        assertEquals(8, inventory.getItem(1).getCount());
        assertTrue(inventory.getItem(2).isEmpty());
        assertEquals(2, inventory.firstEmpty());

        ItemStack[] overflow = inventory.addItem(ItemStack.from(ItemTypes.DIRT, 56));

        assertEquals(0, overflow.length);
        assertEquals(64, inventory.getItem(1).getCount());
        assertTrue(inventory.getItem(2).isEmpty());
        assertEquals(2, inventory.firstEmpty());

        ItemStack[] fitted = inventory.addItem(ItemStack.from(ItemTypes.DIRT, 64));

        assertEquals(0, fitted.length);
        assertEquals(64, inventory.getItem(2).getCount());

        ItemStack[] homeless = inventory.addItem(ItemStack.from(ItemTypes.DIRT));

        assertEquals(1, homeless.length);
        assertEquals(1, homeless[0].getCount());

        inventory.clear();

        assertTrue(inventory.getItem(0).isEmpty());
        assertTrue(inventory.getItem(1).isEmpty());
        assertTrue(inventory.getItem(2).isEmpty());
        assertEquals(0, inventory.firstEmpty());
    }

    @Test
    void sectionWritesReachUnequalInventories() {
        CloudInventory first = new CloudInventory(1);
        CloudInventory second = new CloudInventory(2);
        CloudInventory inventory = new CloudSectionInventory(
                List.of(CloudSectionInventory.Section.of(first), CloudSectionInventory.Section.of(second)));
        ItemStack stone = ItemStack.from(ItemTypes.STONE);
        ItemStack dirt = ItemStack.from(ItemTypes.DIRT);

        inventory.setContents(new ItemStack[]{stone, dirt});

        assertEquals(3, inventory.size());
        assertEquals(stone, first.getItem(0));
        assertEquals(dirt, second.getItem(0));
        assertSame(ItemStack.EMPTY, second.getItem(1));
    }

    @Test
    void failedSectionWriteBatchRestoresBothInventories() {
        CloudInventory first = new CloudInventory(1);
        CloudInventory second = new CloudInventory(2);
        CloudInventory inventory = new CloudSectionInventory(
                List.of(CloudSectionInventory.Section.of(first), CloudSectionInventory.Section.of(second)));
        ItemStack stone = ItemStack.from(ItemTypes.STONE);

        assertThrows(IllegalStateException.class, () -> CloudInventory.applySlotWrites(() -> {
            inventory.setItem(0, stone);
            inventory.setItem(2, stone);
            throw new IllegalStateException("Abort slot writes");
        }));

        assertSame(ItemStack.EMPTY, first.getItem(0));
        assertSame(ItemStack.EMPTY, second.getItem(1));
    }
}
