package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.Hopper;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.BlockHopperSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.component.HopperBlockHandlers;
import org.cloudburstmc.server.blockentity.data.CloudHopperData;
import org.cloudburstmc.server.inventory.InventoryListener;
import org.cloudburstmc.server.inventory.ItemTransfer;
import org.cloudburstmc.server.inventory.TransferInventory;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.function.BooleanSupplier;

public class HopperBlockEntity extends ContainerBlockEntity implements Hopper, BlockHopperSlotGroup {

    public static final int MOVE_ITEM_SPEED = 8;

    private static final float PICKUP_BOTTOM = 11f / 16f;

    private final CloudHopperData persistenceState;
    private final BoundingBox pickupArea;
    private long tickedGameTime;

    public HopperBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudHopperData state = new CloudHopperData();
        super(type, chunk, position, state);
        this.persistenceState = state;
        state.setItems(this.storage(state.getItems().size()));
        this.pickupArea = new BoundingBox(position.getX(), position.getY() + PICKUP_BOTTOM, position.getZ(),
                position.getX() + 1, position.getY() + 2, position.getZ() + 1);
    }

    @Override
    public SlotGroupType<? extends SlotGroup> getSlotGroupType() {
        return SlotGroupTypes.HOPPER;
    }

    @Override
    public Hopper getBlockEntity() {
        return this;
    }

    @Override
    protected CloudHopperData data() {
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

    public int getTransferCooldown() {
        return data().getTransferCooldown();
    }

    public void setTransferCooldown(int transferCooldown) {
        data().setTransferCooldown(transferCooldown);
    }

    public boolean isOnCooldown() {
        return this.getTransferCooldown() > 0;
    }

    @Override
    public boolean onUpdate() {
        if (this.isClosed()) {
            return false;
        }

        super.onUpdate();
        this.setTransferCooldown(this.getTransferCooldown() - 1);
        this.tickedGameTime = this.getLevel().getGameTime();
        if (!this.isOnCooldown()) {
            this.setTransferCooldown(0);
            this.tryMoveItems(this::suckInItems);
        }

        return true;
    }

    /**
     * Picks up an item entity inside the hopper's pickup area, pushing first as a normal transfer
     * does.
     *
     * @param entity the item entity
     */
    public void entityInside(DroppedItem entity) {
        if (!entity.getItem().isEmpty() && entity.getBoundingBox().intersects(this.pickupArea)) {
            this.tryMoveItems(() -> ItemTransfer.pickUp(this.getLevel(), this, entity));
        }
    }

    @Override
    public void filledFromEmpty(@Nullable TransferInventory from) {
        if (this.getTransferCooldown() > MOVE_ITEM_SPEED) {
            return;
        }

        boolean tickedFirst = from instanceof HopperBlockEntity source && this.tickedGameTime >= source.tickedGameTime;
        this.setTransferCooldown(tickedFirst ? MOVE_ITEM_SPEED - 1 : MOVE_ITEM_SPEED);
    }

    @Override
    public void transferChanged() {
        this.setDirty();
    }

    @Override
    public void close() {
        if (!this.isClosed()) {
            for (InventoryListener listener : new HashSet<>(this.getInventoryStorage().getListeners())) {
                if (listener instanceof CloudPlayer player) {
                    player.closeInventory();
                }
            }

            super.close();
        }
    }

    @Override
    public void onBreak() {
        for (ItemStack content : this.getInventoryStorage().getContents()) {
            this.dropItemOnBreak(content);
        }
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }

    private void tryMoveItems(BooleanSupplier fill) {
        if (this.isOnCooldown() || !HopperBlockHandlers.isEnabled(this.getBlockState())) {
            return;
        }

        boolean changed = false;
        if (!this.getInventoryStorage().isEmpty()) {
            changed = this.ejectItems();
        }

        if (!this.inventoryFull()) {
            changed |= fill.getAsBoolean();
        }

        if (changed) {
            this.setTransferCooldown(MOVE_ITEM_SPEED);
            this.setDirty();
        }
    }

    private boolean ejectItems() {
        Direction facing = this.getBlockState().ensureTrait(BlockTraits.FACING_DIRECTION);
        TransferInventory target = ItemTransfer.containerAt(this.getLevel(), facing.relative(this.getPosition()));
        return target != null && ItemTransfer.push(this.getLevel(), this, target, facing.getOpposite());
    }

    private boolean suckInItems() {
        return ItemTransfer.suckInItems(this.getLevel(), this, this.getPosition().toFloat().add(0.5f, 0.5f, 0.5f), true);
    }

    private boolean inventoryFull() {
        Inventory slots = this.getInventoryStorage();
        for (int slot = 0; slot < slots.size(); slot++) {
            ItemStack item = slots.getItem(slot);
            if (item.isEmpty() || item.getCount() != CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_MAX_STACK_SIZE).execute(item)) {
                return false;
            }
        }

        return true;
    }
}
