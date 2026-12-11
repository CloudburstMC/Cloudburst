package org.cloudburstmc.server.inventory;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.entity.vehicle.ChestBoat;
import org.cloudburstmc.api.entity.vehicle.ContainerMinecart;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.inventory.InventoryMoveItemEvent;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.StorageSlotGroup;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.blockentity.AutomatedBlockStorage;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.jspecify.annotations.Nullable;

import java.util.List;

@UtilityClass
public class ItemTransfer {

    /**
     * Gives the container of a block that holds no items in a block entity.
     */
    public static final ComponentType<BlockContainer> CONTAINER = ComponentType.of("cloudburst:item_container", BlockContainer.class);

    /**
     * How far above the bottom of its block a hopper starts picking up items.
     */
    private static final float PICKUP_BOTTOM = 11f / 16f;

    /**
     * Returns the container at a block position.
     *
     * @param level    the level
     * @param position the position
     * @return the container, or null when there is none
     */
    public static @Nullable TransferInventory containerAt(CloudLevel level, Vector3i position) {
        return containerAt(level, position, position.toFloat().add(0.5f, 0.5f, 0.5f));
    }

    /**
     * Returns the container at a block position, looking for container entities in the block sized
     * box around a center.
     *
     * @param level    the level
     * @param position the block position
     * @param center   the center of the box container entities are looked for in
     * @return the container, or null when there is none
     */
    public static @Nullable TransferInventory containerAt(CloudLevel level, Vector3i position, Vector3f center) {
        Block block = level.getBlock(position);
        BlockContainer blockContainer = block.getComponent(CONTAINER);
        if (blockContainer != null) {
            return blockContainer.container(block);
        }

        if (level.getBlockEntity(position) instanceof AutomatedBlockStorage storage) {
            return storage;
        }

        BoundingBox space = new BoundingBox(center.sub(0.5f, 0.5f, 0.5f), center.add(0.5f, 0.5f, 0.5f));
        List<Entity> entities = List.copyOf(level.getNearbyEntities(space, entity -> entity.isAlive() && inventory(entity) != null));
        if (entities.isEmpty()) {
            return null;
        }

        return entityContainer(inventory(entities.get(level.getRandom().nextInt(entities.size()))));
    }

    /**
     * Returns the container of an entity inventory.
     *
     * @param inventory the inventory
     * @return the container
     */
    public static TransferInventory entityContainer(StorageSlotGroup inventory) {
        return new EntityContainer(inventory);
    }

    /**
     * Moves one item out of the first slot that can give one into a container.
     *
     * @param level the level
     * @param from  the container the item leaves
     * @param into  the container the item enters
     * @param face  the face of the receiving container the item enters through
     * @return whether an item moved
     */
    public static boolean push(CloudLevel level, TransferInventory from, TransferInventory into, Direction face) {
        if (isFull(into, face)) {
            return false;
        }

        Inventory slots = from.transferSlots();
        for (int slot = 0; slot < slots.size(); slot++) {
            ItemStack item = slots.getItem(slot);
            if (!item.isEmpty() && moveIn(level, from, into, item.withCount(1), face, from.transferSlotGroup()).isEmpty()) {
                slots.setItem(slot, item.decreaseCount());
                return true;
            }
        }

        return false;
    }

    /**
     * Moves one item out of the bottom of a container, from the first slot that gives one.
     *
     * @param level the level
     * @param from  the container above
     * @param into  the container below
     * @return whether an item moved
     */
    public static boolean pull(CloudLevel level, TransferInventory from, TransferInventory into) {
        Inventory slots = from.transferSlots();
        for (int slot : from.slotsForFace(Direction.DOWN)) {
            ItemStack item = slots.getItem(slot);
            if (!item.isEmpty() && from.canTakeItem(into.transferSlots(), slot, item, Direction.DOWN)
                    && moveIn(level, from, into, item.withCount(1), null, into.transferSlotGroup()).isEmpty()) {
                slots.setItem(slot, item.decreaseCount());
                from.transferChanged();
                return true;
            }
        }

        return false;
    }

    /**
     * Fills a hopper from the container above it, or else from the items lying above it.
     *
     * @param level       the level
     * @param hopper      the hopper slots
     * @param center      the center of the hopper
     * @param gridAligned whether a full block above stops the hopper picking up items
     * @return whether an item moved
     */
    public static boolean suckInItems(CloudLevel level, TransferInventory hopper, Vector3f center, boolean gridAligned) {
        Vector3f aboveCenter = center.add(0, 1, 0);
        Vector3i above = Vector3i.from(aboveCenter.getFloorX(), aboveCenter.getFloorY(), aboveCenter.getFloorZ());
        TransferInventory source = containerAt(level, above, aboveCenter);
        if (source != null) {
            return pull(level, source, hopper);
        }

        if (gridAligned && blocksPickup(level.getBlockState(above))) {
            return false;
        }

        BoundingBox area = new BoundingBox(center.getX() - 0.5f, center.getY() - 0.5f + PICKUP_BOTTOM, center.getZ() - 0.5f,
                center.getX() + 0.5f, center.getY() + 1.5f, center.getZ() + 0.5f);
        return pickUpAny(level, hopper, area);
    }

    /**
     * Picks up the first item entity in an area that fits whole.
     *
     * @param level the level
     * @param into  the container the items enter
     * @param area  the area
     * @return whether a whole item entity was picked up
     */
    public static boolean pickUpAny(CloudLevel level, TransferInventory into, BoundingBox area) {
        for (Entity entity : level.getNearbyEntities(area, entity -> entity instanceof DroppedItem && entity.isAlive() && !entity.isClosed())) {
            if (pickUp(level, into, (DroppedItem) entity)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Picks up as much of an item entity as fits. The entity is removed when all of it fits.
     *
     * @param level  the level
     * @param into   the container the items enter
     * @param entity the item entity
     * @return whether all of it was picked up
     */
    public static boolean pickUp(CloudLevel level, TransferInventory into, DroppedItem entity) {
        ItemStack item = entity.getItem();
        if (item.isEmpty()) {
            return false;
        }

        ItemStack remaining = moveIn(level, null, into, item, null, into.transferSlotGroup());
        if (remaining.isEmpty()) {
            CloudEntity.remove(entity, EntityRemoveCause.PICKUP);
            return true;
        }

        if (remaining.getCount() != item.getCount()) {
            entity.setItem(remaining);
        }

        return false;
    }

    /**
     * Moves a stack into a container after a move event, filling the slots in order.
     *
     * @param level     the level
     * @param from      the container the stack leaves, or null when it comes from the world
     * @param into      the container the stack enters
     * @param stack     the stack
     * @param face      the face of the receiving container the stack enters through, or null for an item
     *                  picked up from the world
     * @param initiator the slots that started the move, named in the move event
     * @return what did not fit
     */
    public static ItemStack moveIn(CloudLevel level, @Nullable TransferInventory from, TransferInventory into, ItemStack stack,
                                   @Nullable Direction face, @Nullable SlotGroup initiator) {
        if (!accepts(into, stack, face) || !moveAllowed(level, from, into, stack, initiator)) {
            return stack;
        }

        int[] slots = face == null ? TransferInventory.allSlots(into.transferSlots()) : into.slotsForFace(face);
        for (int i = 0; i < slots.length && !stack.isEmpty(); i++) {
            stack = moveIntoSlot(from, into, stack, slots[i], face);
        }

        return stack;
    }

    /**
     * Returns whether every slot reachable through a face holds a full stack.
     *
     * @param container the container
     * @param face      the face
     * @return whether the container is full from that face
     */
    public static boolean isFull(TransferInventory container, Direction face) {
        Inventory slots = container.transferSlots();
        for (int slot : container.slotsForFace(face)) {
            ItemStack item = slots.getItem(slot);
            if (item.isEmpty() || item.getCount() < maxStackSize(slots, slot, item)) {
                return false;
            }
        }

        return true;
    }

    private static ItemStack moveIntoSlot(@Nullable TransferInventory from, TransferInventory into, ItemStack stack, int slot,
                                          @Nullable Direction face) {
        if (!into.canPlaceItem(slot, stack, face)) {
            return stack;
        }

        Inventory slots = into.transferSlots();
        ItemStack target = slots.getItem(slot);
        int moved = space(slots, slot, target, stack);
        if (moved <= 0) {
            return stack;
        }

        boolean wasEmpty = isEmpty(slots);
        slots.setItem(slot, target.isEmpty() ? stack.withCount(moved) : target.withCount(target.getCount() + moved));
        if (wasEmpty) {
            into.filledFromEmpty(from);
        }

        into.transferChanged();
        return moved == stack.getCount() ? ItemStack.EMPTY : stack.withCount(stack.getCount() - moved);
    }

    private static boolean accepts(TransferInventory into, ItemStack stack, @Nullable Direction face) {
        Inventory slots = into.transferSlots();
        int[] reachable = face == null ? TransferInventory.allSlots(slots) : into.slotsForFace(face);
        for (int slot : reachable) {
            if (into.canPlaceItem(slot, stack, face) && space(slots, slot, slots.getItem(slot), stack) > 0) {
                return true;
            }
        }

        return false;
    }

    private static int space(Inventory slots, int slot, ItemStack target, ItemStack stack) {
        if (!target.isEmpty() && !target.isStackableWith(stack)) {
            return 0;
        }

        return Math.min(stack.getCount(), maxStackSize(slots, slot, stack) - target.getCount());
    }

    private static int maxStackSize(Inventory slots, int slot, ItemStack item) {
        int itemMax = CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_MAX_STACK_SIZE).execute(item);
        return Math.min(itemMax, slots.getMaxStackSize(slot));
    }

    private static boolean moveAllowed(CloudLevel level, @Nullable TransferInventory from, TransferInventory into, ItemStack stack,
                                       @Nullable SlotGroup initiator) {
        SlotGroup source = from == null ? null : from.transferSlotGroup();
        SlotGroup target = into.transferSlotGroup();
        if (initiator == null || source == null && target == null) {
            return true;
        }

        InventoryMoveItemEvent event = source != null && target != null
                ? InventoryMoveItemEvent.transfer(source, target, initiator, stack)
                : InventoryMoveItemEvent.transferWithWorld(source, target, initiator, stack);
        level.getServer().getEventManager().fire(event);
        return !event.cancellation().isCancelled();
    }

    private static boolean blocksPickup(BlockState state) {
        return BlockSupport.isCollisionShapeFullBlock(state) && !state.is(BlockTags.DOES_NOT_BLOCK_HOPPERS);
    }

    private static boolean isEmpty(Inventory slots) {
        for (int slot = 0; slot < slots.size(); slot++) {
            if (!slots.getItem(slot).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    private static @Nullable StorageSlotGroup inventory(Entity entity) {
        return switch (entity) {
            case ContainerMinecart minecart -> minecart.getInventory();
            case ChestBoat boat -> boat.getInventory();
            default -> null;
        };
    }

    /**
     * Gives the container of a block.
     */
    @FunctionalInterface
    public interface BlockContainer {

        /**
         * Returns the container of a block as it is now.
         *
         * @param block the block
         * @return the container
         */
        TransferInventory container(Block block);
    }

    private record EntityContainer(StorageSlotGroup inventory) implements TransferInventory {

        @Override
        public Inventory transferSlots() {
            return this.inventory;
        }

        @Override
        public SlotGroup transferSlotGroup() {
            return this.inventory;
        }
    }
}
