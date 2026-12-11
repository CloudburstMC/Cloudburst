package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.data.CloudBlockEntityData;
import org.cloudburstmc.server.inventory.CloudInventory;

/**
 * Base class for block entities that own a {@link CloudInventory} (item storage).
 *
 * <p>The storage lives in the block entity's data instance; this class only delegates to it.
 * Subclasses return their DTO's container from {@link #items()} and override
 * {@link #getInventoryStorage()} only when they expose a different view, like a paired chest's
 * combined container.</p>
 *
 * <p>This class intentionally does <em>not</em> implement
 * {@link org.cloudburstmc.api.inventory.slot.SlotGroup}. The view/slot-group abstraction
 * belongs to the inventory view layer; block entities are responsible only for storage
 * and NBT serialisation. Concrete subclasses expose a typed view interface
 * (e.g. {@link org.cloudburstmc.api.inventory.slot.BlockHopperSlotGroup}) directly on the
 * block-entity class when required by the hopper/dropper/dispenser/crafter logic that
 * needs to interact with the container outside of a player-opened view.</p>
 */
public abstract class ContainerBlockEntity extends BaseBlockEntity implements AutomatedBlockStorage {

    public ContainerBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        this(type, chunk, position, new CloudBlockEntityData());
    }

    protected ContainerBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position, CloudBlockEntityData state) {
        super(type, chunk, position, state);
    }

    /**
     * Returns the single storage container held by this block entity's data instance.
     * Slot accessors use this; {@link #getInventoryStorage()} may return a wider view.
     *
     * @return the DTO's container
     */
    protected abstract Inventory items();

    public CloudInventory getInventoryStorage() {
        return (CloudInventory) items();
    }

    public ItemStack getItem(int slot) {
        return items().getItem(slot);
    }

    public void setItem(int slot, ItemStack itemStack) {
        items().setItem(slot, itemStack);
    }

    public int size() {
        return items().size();
    }

    @Override
    public Inventory transferSlots() {
        return this.getInventoryStorage();
    }

    public BlockEntity getBlockEntity() {
        return this;
    }

    /**
     * Runs after a slot of this block entity's storage changes.
     *
     * @param slot the slot that changed
     */
    protected void slotChanged(int slot) {
        this.contentsChanged();
    }

    /**
     * Runs after a slot of this block entity's storage changes, unless {@link #slotChanged} is
     * replaced.
     */
    protected void contentsChanged() {
        this.setChanged();
    }

    /**
     * Creates storage that reports its slot changes to this block entity.
     *
     * @param size the slot count
     * @return the storage
     */
    protected BlockEntityStorage storage(int size) {
        return this.bind(new BlockEntityStorage(size));
    }

    /**
     * Makes storage report its slot changes to this block entity.
     *
     * @param storage the storage
     * @return the same storage
     */
    protected <T extends BlockEntityStorage> T bind(T storage) {
        storage.bind(this);
        return storage;
    }
}
