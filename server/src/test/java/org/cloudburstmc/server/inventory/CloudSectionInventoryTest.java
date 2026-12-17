package org.cloudburstmc.server.inventory;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CloudSectionInventoryTest {

    private static final ItemStack STONE = ItemStack.from(ItemTypes.STONE);

    @Test
    void slotsFollowTheSectionsInOrder() {
        CloudInventory first = new CloudInventory(2);
        CloudInventory second = new CloudInventory(3);
        second.setItem(0, STONE);
        CloudSectionInventory sections = sections(first, second);

        assertEquals(5, sections.size());
        assertEquals(STONE, sections.getItem(2));

        sections.setItem(1, STONE);
        assertEquals(STONE, first.getItem(1));
    }

    @Test
    void aWriteThroughTheSectionsReachesBothInventoriesListeners() {
        CloudInventory owner = new CloudInventory(3);
        CloudSectionInventory sections = sections(new CloudInventory(2), owner);
        Changes ownerChanges = new Changes();
        Changes shownChanges = new Changes();
        owner.addInventoryListener(ownerChanges);
        sections.addInventoryListener(shownChanges);

        sections.setItem(3, STONE);

        assertEquals(List.of(1), ownerChanges.slots);
        assertEquals(List.of(3), shownChanges.slots);
    }

    @Test
    void ownerChangesReachTheSectionsOnlyWhileTheyHaveListeners() {
        CloudInventory owner = new CloudInventory(3);
        CloudSectionInventory sections = sections(new CloudInventory(2), owner);
        Changes shownChanges = new Changes();
        sections.addInventoryListener(shownChanges);

        owner.setItem(2, STONE);
        sections.removeInventoryListener(shownChanges);
        owner.setItem(0, STONE);

        assertEquals(List.of(4), shownChanges.slots);
        assertTrue(owner.getListeners().isEmpty());
    }

    private static CloudSectionInventory sections(CloudInventory... inventories) {
        List<CloudSectionInventory.Section> sections = new ArrayList<>();
        for (CloudInventory inventory : inventories) {
            sections.add(CloudSectionInventory.Section.of(inventory));
        }
        return new CloudSectionInventory(sections);
    }

    private static class Changes implements InventoryListener {

        private final List<Integer> slots = new ArrayList<>();

        @Override
        public void onInventoryAdded(InventoryStorage inventory) {
        }

        @Override
        public void onInventoryRemoved(InventoryStorage inventory) {
        }

        @Override
        public void onInventorySlotChange(InventoryStorage inventory, int slot) {
            this.slots.add(slot);
        }

        @Override
        public void onInventoryContentsChange(InventoryStorage inventory) {
        }

        @Override
        public void onInventoryDataChange(InventoryStorage inventory, int property, int value) {
        }
    }
}
