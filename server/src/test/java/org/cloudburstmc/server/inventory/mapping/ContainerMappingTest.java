package org.cloudburstmc.server.inventory.mapping;

import org.cloudburstmc.api.inventory.slot.OffhandSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContainerMappingTest {

    @Test
    void mapsOnlyTheOffhandProtocolSlot() {
        ContainerMapping mapping = ContainerMapping.forOffhand(InterfaceProxy.create(OffhandSlotGroup.class));

        assertEquals(0, mapping.getInventorySlot(1));
        assertThrows(IllegalArgumentException.class, () -> mapping.getInventorySlot(0));
        assertThrows(IllegalArgumentException.class, () -> mapping.getInventorySlot(2));
    }

    @Test
    void mapsOnlyTheDeclaredRangeWithinASharedView() {
        SlotGroup slotGroup = InterfaceProxy.create(SlotGroup.class);
        ContainerMapping mapping = new ContainerMapping(ContainerSlotType.BREWING_RESULT, slotGroup, 1, 3, 1);

        assertEquals(1, mapping.getInventorySlot(0));
        assertEquals(3, mapping.getInventorySlot(2));
        assertThrows(IllegalArgumentException.class, () -> mapping.getInventorySlot(-1));
        assertThrows(IllegalArgumentException.class, () -> mapping.getInventorySlot(3));
    }

    @Test
    void mapsSharedCartographyViewsToFixedUISlotsInBothDirections() {
        SlotGroup slotGroup = InterfaceProxy.create(SlotGroup.class);
        ContainerSlotType[] types = {
                ContainerSlotType.CARTOGRAPHY_INPUT, ContainerSlotType.CARTOGRAPHY_ADDITIONAL,
                ContainerSlotType.CARTOGRAPHY_RESULT, ContainerSlotType.CREATED_OUTPUT
        };

        int[] localSlots = {0, 1, 2, 2};
        int[] protocolSlots = {12, 13, 50, 50};

        for (int i = 0; i < types.length; i++) {
            UIContainerMapping mapping = new UIContainerMapping(types[i], slotGroup, localSlots[i]);
            assertEquals(localSlots[i], mapping.getInventorySlot(protocolSlots[i]));
            assertEquals(protocolSlots[i], mapping.getProtocolSlot(localSlots[i]));
            assertThrows(IllegalArgumentException.class, () -> mapping.getProtocolSlot(-1));
        }
    }

    @Test
    void mapsAbsoluteProtocolSlotsToTheirSharedViewSlots() {
        SlotGroup slotGroup = InterfaceProxy.create(SlotGroup.class);
        ContainerMapping mapping = new ContainerMapping(ContainerSlotType.ANVIL_RESULT, slotGroup, 2, 1, -48);

        assertEquals(2, mapping.getInventorySlot(50));
        assertThrows(IllegalArgumentException.class, () -> mapping.getInventorySlot(49));
    }
}
