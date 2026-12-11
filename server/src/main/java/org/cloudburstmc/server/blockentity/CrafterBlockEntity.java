package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.Crafter;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.CrafterSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.data.CloudCrafterData;
import org.cloudburstmc.server.inventory.InventoryListener;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;

public class CrafterBlockEntity extends ContainerBlockEntity implements Crafter, CrafterSlotGroup {

    private static final int SIZE = 9;
    private static final String CLIENT_DISABLED_SLOTS = "disabled_slots";
    private static final String CLIENT_CRAFTING_TICKS = "crafting_ticks_remaining";

    private final CloudCrafterData persistenceState;
    private int craftingTicksRemaining;

    public CrafterBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudCrafterData state = new CloudCrafterData();
        super(type, chunk, position, state);
        this.persistenceState = state;
        state.setItems(this.storage(SIZE));
    }

    private static void checkSlot(int slot) {
        if (slot < 0 || slot >= SIZE) {
            throw new IndexOutOfBoundsException("Crafter slot must be 0–8, got " + slot);
        }
    }

    @Override
    public SlotGroupType<? extends SlotGroup> getSlotGroupType() {
        return SlotGroupTypes.CRAFTER;
    }

    @Override
    public Crafter getBlockEntity() {
        return this;
    }

    @Override
    protected CloudCrafterData data() {
        return this.persistenceState;
    }

    @Override
    protected Inventory items() {
        return data().getItems();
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

    @Override
    public boolean isSlotDisabled(int slot) {
        checkSlot(slot);
        return (data().getDisabledSlots() & (1 << slot)) != 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack item, @Nullable Direction face) {
        if (this.isSlotDisabled(slot)) {
            return false;
        }

        ItemStack current = this.getItem(slot);
        if (current.isEmpty()) {
            return true;
        }

        int maxStackSize = CloudItemRegistry.get().requireComponent(current.getType(), ItemBehaviors.GET_MAX_STACK_SIZE).execute(current);
        if (current.getCount() >= maxStackSize) {
            return false;
        }

        for (int later = slot + 1; later < this.size(); later++) {
            if (this.isSlotDisabled(later)) {
                continue;
            }

            ItemStack other = this.getItem(later);
            if (other.isEmpty() || other.getCount() < current.getCount() && other.isStackableWith(current)) {
                return false;
            }
        }

        return true;
    }

    @Override
    public void setSlotDisabled(int slot, boolean disabled) {
        checkSlot(slot);
        short old = data().getDisabledSlots();
        short disabledSlots = disabled ? (short) (old | 1 << slot) : (short) (old & ~(1 << slot));
        if (disabledSlots == old) {
            return;
        }

        data().setDisabledSlots(disabledSlots);
        this.queueClientUpdate();
        this.setChanged();
    }

    public boolean toggleSlot(int slot, boolean disabled) {
        if (slot < 0 || slot >= SIZE || !this.getItem(slot).isEmpty()) {
            return false;
        }

        this.setSlotDisabled(slot, disabled);
        return true;
    }

    public void setCraftingTicksRemaining(int ticks) {
        this.craftingTicksRemaining = ticks;
        this.queueClientUpdate();
        this.scheduleUpdate();
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        tag.putShort(CLIENT_DISABLED_SLOTS, data().getDisabledSlots());
        tag.putInt(CLIENT_CRAFTING_TICKS, this.craftingTicksRemaining);
    }

    @Override
    public boolean onUpdate() {
        super.onUpdate();
        if (this.isClosed() || this.craftingTicksRemaining <= 0) {
            return false;
        }

        this.craftingTicksRemaining--;
        if (this.craftingTicksRemaining > 0) {
            return true;
        }

        this.queueClientUpdate();
        this.getLevel().setBlockState(this.getPosition(), this.getBlockState().withTrait(BlockTraits.CRAFTER_CRAFTING, false));
        return false;
    }

    @Override
    public boolean isPowered() {
        return getBlockState().ensureTrait(BlockTraits.CRAFTER_TRIGGERED);
    }
}
