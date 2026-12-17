package org.cloudburstmc.server.inventory;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.inventory.slot.CloudSlotGroup;

import java.util.List;
import java.util.Objects;

/**
 * Shows sections of other inventories, in order, as one inventory. Writes go through the inventory that owns each
 * slot, so its viewers see them, and changes to those inventories reach this inventory's listeners.
 */
public class CloudSectionInventory extends CloudInventory {

    private final List<Section> sections;
    private final int[] starts;
    private final InventoryListener forwarder = new Forwarder();

    public CloudSectionInventory(List<Section> sections) {
        this(List.copyOf(sections), starts(sections));
    }

    private CloudSectionInventory(List<Section> sections, int[] starts) {
        super(new SectionStorage(sections, starts));
        this.sections = sections;
        this.starts = starts;
    }

    @Override
    public int getMaxStackSize(int slot) {
        int section = section(this.starts, slot);
        return this.sections.get(section).maxStackSize(slot - this.starts[section]);
    }

    @Override
    public void setItem(int index, @NonNull ItemStack item) {
        Objects.requireNonNull(item, "item");
        checkSlotIndex(index);
        int section = section(this.starts, index);
        this.sections.get(section).set(index - this.starts[section], item);
    }

    /**
     * Listens to the shown inventories only while something listens to this one, so a closed view does not stay
     * attached to them.
     */
    @Override
    public void addInventoryListener(InventoryListener listener) {
        if (this.listeners.isEmpty()) {
            for (Section section : this.sections) {
                section.inventory().addInventoryListener(this.forwarder);
            }
        }
        super.addInventoryListener(listener);
    }

    @Override
    public void removeInventoryListener(InventoryListener listener) {
        super.removeInventoryListener(listener);
        if (this.listeners.isEmpty()) {
            for (Section section : this.sections) {
                section.inventory().removeInventoryListener(this.forwarder);
            }
        }
    }

    private static int[] starts(List<Section> sections) {
        if (sections.isEmpty()) {
            throw new IllegalArgumentException("At least one section is required");
        }

        int[] starts = new int[sections.size() + 1];
        for (int index = 0; index < sections.size(); index++) {
            starts[index + 1] = Math.addExact(starts[index], sections.get(index).size());
        }

        return starts;
    }

    private static int section(int[] starts, int slot) {
        Objects.checkIndex(slot, starts[starts.length - 1]);
        int section = 0;
        while (slot >= starts[section + 1]) {
            section++;
        }
        return section;
    }

    /**
     * A run of {@code size} slots of an inventory, starting at {@code offset}.
     */
    public record Section(CloudInventory inventory, int offset, int size) {

        public Section {
            Objects.requireNonNull(inventory, "inventory");
            Objects.checkFromIndexSize(offset, size, inventory.size());
        }

        public static Section of(CloudInventory inventory) {
            return new Section(inventory, 0, inventory.size());
        }

        public static Section of(CloudSlotGroup group) {
            int offset = group.size() == 0 ? 0 : group.getStorageSlot(0);
            return new Section(group.getInventoryStorage(), offset, group.size());
        }

        private ItemStack get(int slot) {
            return this.inventory.getItem(this.offset + slot);
        }

        private void set(int slot, ItemStack item) {
            this.inventory.setItem(this.offset + slot, item);
        }

        private int maxStackSize(int slot) {
            return this.inventory.getMaxStackSize(this.offset + slot);
        }

        /**
         * Returns the slot in this section that shows the inventory's slot, or -1 if none does.
         */
        private int localSlot(int inventorySlot) {
            int slot = inventorySlot - this.offset;
            return slot >= 0 && slot < this.size ? slot : -1;
        }
    }

    private record SectionStorage(List<Section> sections, int[] starts) implements SlotStorage {

        @Override
        public ItemStack get(int slot) {
            int section = section(this.starts, slot);
            return this.sections.get(section).get(slot - this.starts[section]);
        }

        @Override
        public void set(int slot, ItemStack itemStack) {
            throw new UnsupportedOperationException("Sections are written through their own inventories");
        }

        @Override
        public int size() {
            return this.starts[this.starts.length - 1];
        }

        @Override
        public ItemStack[] getContents() {
            ItemStack[] contents = new ItemStack[this.size()];
            for (int slot = 0; slot < contents.length; slot++) {
                contents[slot] = this.get(slot);
            }
            return contents;
        }
    }

    /**
     * Passes changes in the shown inventories on as changes to the slots that show them.
     */
    private class Forwarder implements InventoryListener {

        @Override
        public void onInventoryAdded(InventoryStorage inventory) {
        }

        @Override
        public void onInventoryRemoved(InventoryStorage inventory) {
        }

        @Override
        public void onInventorySlotChange(InventoryStorage inventory, int slot) {
            for (int index = 0; index < CloudSectionInventory.this.sections.size(); index++) {
                Section section = CloudSectionInventory.this.sections.get(index);
                int local = section.inventory() == inventory ? section.localSlot(slot) : -1;
                if (local >= 0) {
                    int shown = CloudSectionInventory.this.starts[index] + local;
                    for (InventoryListener listener : CloudSectionInventory.this.listeners) {
                        listener.onInventorySlotChange(CloudSectionInventory.this, shown);
                    }
                }
            }
        }

        @Override
        public void onInventoryContentsChange(InventoryStorage inventory) {
            for (InventoryListener listener : CloudSectionInventory.this.listeners) {
                listener.onInventoryContentsChange(CloudSectionInventory.this);
            }
        }

        @Override
        public void onInventoryDataChange(InventoryStorage inventory, int property, int value) {
        }
    }
}
