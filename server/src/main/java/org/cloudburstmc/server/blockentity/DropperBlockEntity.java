package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.Dropper;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.BlockDropperSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.data.CloudDropperData;
import org.cloudburstmc.server.inventory.InventoryListener;

import java.util.HashSet;

/**
 * Block entity implementation for a dropper: a 9-slot container that ejects one item into the world
 * or into an adjacent container when triggered by redstone.
 */
public class DropperBlockEntity extends ContainerBlockEntity implements Dropper, BlockDropperSlotGroup {

    private final CloudDropperData persistenceState;

    public DropperBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudDropperData state = new CloudDropperData();
        super(type, chunk, position, state);
        this.persistenceState = state;
        state.setItems(this.storage(state.getItems().size()));
    }

    @Override
    public SlotGroupType<? extends SlotGroup> getSlotGroupType() {
        return SlotGroupTypes.DROPPER;
    }

    @Override
    public Dropper getBlockEntity() {
        return this;
    }

    @Override
    protected CloudDropperData data() {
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
