package org.cloudburstmc.server.inventory.slot;

import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.inventory.CloudInventory;

import java.util.Objects;

/**
 * Root abstract base class for all server-side slot group implementations. Stores the
 * {@link SlotGroupType}, backing {@link org.cloudburstmc.server.inventory.CloudInventory},
 * slot count, and offset, and validates type compatibility at construction time.
 */
public abstract class CloudSlotGroup implements SlotGroup {

    protected final SlotGroupType<?> type;
    protected final CloudInventory inventoryStorage;
    protected final int size;
    protected final int offset;

    protected CloudSlotGroup(SlotGroupType<?> type, CloudInventory inventoryStorage) {
        this(type, inventoryStorage, inventoryStorage.size(), 0);
    }

    protected CloudSlotGroup(SlotGroupType<?> type, CloudInventory inventoryStorage, int size, int offset) {
        if (!type.getSlotGroupClass().isInstance(this)) {
            throw new IllegalArgumentException("Invalid slot group type");
        }
        this.type = type;
        this.inventoryStorage = inventoryStorage;
        this.size = size;
        this.offset = offset;
    }

    @Override
    public SlotGroupType<?> getSlotGroupType() {
        return type;
    }

    /**
     * Returns the backing {@link CloudInventory} for this slot group.
     * <p>
     * This is a server-internal accessor. Plugin code should use the typed slot
     * accessors on the view interfaces instead.
     *
     * @return the underlying storage
     */
    public CloudInventory getInventoryStorage() {
        return inventoryStorage;
    }

    /**
     * Translates a slot in this group to its backing storage's slot.
     */
    public int getStorageSlot(int slot) {
        return Objects.checkIndex(slot, this.size) + this.offset;
    }

    @Override
    public ItemStack getItem(int slot) {
        return inventoryStorage.getItem(this.getStorageSlot(slot));
    }

    @Override
    public void setItem(int slot, ItemStack itemStack) {
        inventoryStorage.setItem(this.getStorageSlot(slot), itemStack);
    }

    @Override
    public int size() {
        return size;
    }
}
