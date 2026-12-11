package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.Barrel;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.BlockStorageSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.data.CloudBarrelData;
import org.cloudburstmc.server.inventory.InventoryListener;

import java.util.HashSet;

/**
 * Block entity implementation for a barrel: a 27-slot storage container.
 */
public class BarrelBlockEntity extends ContainerBlockEntity implements Barrel, BlockStorageSlotGroup {

    private final CloudBarrelData persistenceState;

    public BarrelBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudBarrelData state = new CloudBarrelData();
        super(type, chunk, position, state);
        this.persistenceState = state;
        state.setItems(this.storage(state.getItems().size()));
    }

    @Override
    public SlotGroupType<? extends SlotGroup> getSlotGroupType() {
        return SlotGroupTypes.BARREL;
    }

    @Override
    protected CloudBarrelData data() {
        return this.persistenceState;
    }

    @Override
    protected Inventory items() {
        return data().getItems();
    }

    public String getLootTable() {
        return data().getLootTable();
    }

    public Integer getLootTableSeed() {
        return data().getLootTableSeed();
    }

    @Override
    public void close() {
        if (!this.isClosed()) {
            for (InventoryListener listener : new HashSet<>(this.getInventoryStorage().getListeners())) {
                listener.onInventoryRemoved(this.getInventoryStorage());
            }
            super.close();
        }
    }

    @Override
    public void onBreak() {
        for (ItemStack content : this.getInventoryStorage().getContents()) {
            this.dropItemOnBreak(content);
        }
        this.getInventoryStorage().clear(); // Stop items from being moved around by another player in the inventory
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }
}
