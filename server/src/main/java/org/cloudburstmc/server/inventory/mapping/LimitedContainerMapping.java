package org.cloudburstmc.server.inventory.mapping;

import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;

public class LimitedContainerMapping extends ContainerMapping {

    public LimitedContainerMapping(ContainerSlotType slotType, SlotGroup slotGroup, int size) {
        super(slotType, slotGroup, size, 0);
    }
}
