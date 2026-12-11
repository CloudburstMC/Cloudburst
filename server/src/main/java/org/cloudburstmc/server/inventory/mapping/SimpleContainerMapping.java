package org.cloudburstmc.server.inventory.mapping;

import org.cloudburstmc.api.inventory.slot.ArmorSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.slot.CloudPlayerInventorySlotGroup;

public class SimpleContainerMapping extends ContainerMapping {

    public SimpleContainerMapping(ContainerSlotType slotType, SlotGroup slotGroup) {
        super(slotType, slotGroup, slotGroup.size(), 0);
    }

    public static SimpleContainerMapping forPlayerInventory(CloudPlayerInventorySlotGroup slotGroup) {
        return new SimpleContainerMapping(ContainerSlotType.INVENTORY, slotGroup);
    }

    public static SimpleContainerMapping forArmor(ArmorSlotGroup slotGroup) {
        return new SimpleContainerMapping(ContainerSlotType.ARMOR, slotGroup);
    }
}
