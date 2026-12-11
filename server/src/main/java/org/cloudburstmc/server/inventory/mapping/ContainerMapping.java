package org.cloudburstmc.server.inventory.mapping;

import lombok.Getter;
import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;

public class ContainerMapping {

    @Getter
    protected final ContainerSlotType slotType;
    protected final int firstInventorySlot;
    protected final int size;
    protected final int offset;
    @Getter
    protected final SlotGroup slotGroup;

    public ContainerMapping(ContainerSlotType slotType, SlotGroup slotGroup, int size, int offset) {
        this(slotType, slotGroup, 0, size, offset);
    }

    public ContainerMapping(ContainerSlotType slotType, SlotGroup slotGroup, int firstInventorySlot, int size, int offset) {
        this.slotType = slotType;
        this.slotGroup = slotGroup;
        this.firstInventorySlot = firstInventorySlot;
        this.size = size;
        this.offset = offset;
    }

    public static ContainerMapping forOffhand(OffhandSlotGroup slotGroup) {
        return new ContainerMapping(ContainerSlotType.OFFHAND, slotGroup, 1, -1);
    }

    public int getInventorySlot(int screenSlot) {
        int inventorySlot = screenSlot + this.offset;
        if (!this.containsInventorySlot(inventorySlot)) {
            throw new IllegalArgumentException("Invalid slot " + screenSlot + " for " + this.slotType);
        }

        return inventorySlot;
    }

    public boolean containsInventorySlot(int inventorySlot) {
        return inventorySlot >= this.firstInventorySlot && inventorySlot < this.firstInventorySlot + this.size;
    }

    public int getProtocolSlot(int inventorySlot) {
        if (!this.containsInventorySlot(inventorySlot)) {
            throw new IllegalArgumentException("Invalid inventory slot " + inventorySlot + " for " + this.slotType);
        }

        return inventorySlot - this.offset;
    }
}
