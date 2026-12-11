package org.cloudburstmc.server.inventory.view;

import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudSmithingSlotGroup;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SmithingSlotMappingTest {

    @Test
    void mapsTheSmithingGridAndBothResultNamesToBedrockUiSlots() {
        CloudSmithingSlotGroup slotGroup = new CloudSmithingSlotGroup(() -> {});
        assertSlot(slotGroup, ContainerSlotType.SMITHING_TABLE_TEMPLATE, CloudSmithingSlotGroup.TEMPLATE_SLOT, 53);
        assertSlot(slotGroup, ContainerSlotType.SMITHING_TABLE_INPUT, CloudSmithingSlotGroup.BASE_SLOT, 51);
        assertSlot(slotGroup, ContainerSlotType.SMITHING_TABLE_MATERIAL, CloudSmithingSlotGroup.ADDITION_SLOT, 52);
        assertSlot(slotGroup, ContainerSlotType.SMITHING_TABLE_RESULT, CloudSmithingSlotGroup.RESULT_SLOT, 50);
        assertSlot(slotGroup, ContainerSlotType.CREATED_OUTPUT, CloudSmithingSlotGroup.RESULT_SLOT, 50);
    }

    private static void assertSlot(CloudSmithingSlotGroup slotGroup, ContainerSlotType type, int inventorySlot, int protocolSlot) {
        UIContainerMapping mapping = new UIContainerMapping(type, slotGroup, inventorySlot);
        assertEquals(inventorySlot, mapping.getInventorySlot(protocolSlot));
        assertEquals(protocolSlot, mapping.getProtocolSlot(inventorySlot));
    }
}
