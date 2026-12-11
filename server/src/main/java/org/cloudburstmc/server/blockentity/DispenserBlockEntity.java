package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.Dispenser;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.BlockDispenserSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.data.CloudDispenserData;
import org.cloudburstmc.server.inventory.InventoryListener;

import java.util.HashSet;

/**
 * Block entity implementation for a dispenser: a 9-slot container that fires or uses items
 * based on item type when triggered by redstone.
 */
public class DispenserBlockEntity extends ContainerBlockEntity implements Dispenser, BlockDispenserSlotGroup {

    private final CloudDispenserData persistenceState;

    public DispenserBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudDispenserData state = new CloudDispenserData();
        super(type, chunk, position, state);
        this.persistenceState = state;
        state.setItems(this.storage(state.getItems().size()));
    }

    @Override
    public SlotGroupType<? extends SlotGroup> getSlotGroupType() {
        return SlotGroupTypes.DISPENSER;
    }

    @Override
    public Dispenser getBlockEntity() {
        return this;
    }

    @Override
    protected CloudDispenserData data() {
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
        this.getInventoryStorage().clear();
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }
}
