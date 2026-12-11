package org.cloudburstmc.api.inventory.slot;

/**
 * Represents a 3×3 grid of 9 item slots (indices 0–8, row-major order:
 * slot 0 = top-left, slot 8 = bottom-right).
 *
 * @see DispenserSlotGroup
 * @see DropperSlotGroup
 * @see CrafterSlotGroup
 */
public interface GridSlotGroup extends SlotGroup {
}
