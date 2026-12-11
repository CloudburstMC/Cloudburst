package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudGrindstoneSlotGroup;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GrindstoneSlotMappingTest {

    @Test
    void mapsInputsAndBothResultNamesToBedrockUiSlots() {
        CloudGrindstoneSlotGroup slotGroup = new CloudGrindstoneSlotGroup(() -> {});

        assertSlot(slotGroup, ContainerSlotType.GRINDSTONE_INPUT, CloudGrindstoneSlotGroup.INPUT_SLOT, 16);
        assertSlot(slotGroup, ContainerSlotType.GRINDSTONE_ADDITIONAL, CloudGrindstoneSlotGroup.ADDITIONAL_SLOT, 17);
        assertSlot(slotGroup, ContainerSlotType.GRINDSTONE_RESULT, CloudGrindstoneSlotGroup.RESULT_SLOT, 50);
        assertSlot(slotGroup, ContainerSlotType.CREATED_OUTPUT, CloudGrindstoneSlotGroup.RESULT_SLOT, 50);
    }

    private static void assertSlot(CloudGrindstoneSlotGroup slotGroup, ContainerSlotType type, int inventorySlot, int protocolSlot) {
        UIContainerMapping mapping = new UIContainerMapping(type, slotGroup, inventorySlot);
        assertEquals(inventorySlot, mapping.getInventorySlot(protocolSlot));
        assertEquals(protocolSlot, mapping.getProtocolSlot(inventorySlot));
    }
}
