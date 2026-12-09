package org.cloudburstmc.server.container.screen;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.server.container.CloudVirtualInventory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VirtualInventoryLimitsTest {

    @Test
    void acceptsEveryClientCapacity() {
        for (int size = 1; size <= 54; size++) {
            int capacity = size;
            assertDoesNotThrow(() -> CloudVirtualInventory.validateSize(capacity));
        }
    }

    @Test
    void rejectsInvalidCapacities() {
        assertThrows(IllegalArgumentException.class, () -> CloudVirtualInventory.validateSize(0));
        assertThrows(IllegalArgumentException.class, () -> CloudVirtualInventory.validateSize(55));
    }

    @Test
    void measuresTitleLimitInUtf8Bytes() {
        assertDoesNotThrow(() -> CloudVirtualInventory.validateTitle(Component.text("a".repeat(256))));
        assertThrows(IllegalArgumentException.class, () -> CloudVirtualInventory.validateTitle(Component.text("a".repeat(257))));
        String twoByteCharacter = "\u00e9";
        assertDoesNotThrow(() -> CloudVirtualInventory.validateTitle(Component.text(twoByteCharacter.repeat(128))));
        assertThrows(IllegalArgumentException.class, () -> CloudVirtualInventory.validateTitle(Component.text(twoByteCharacter.repeat(129))));
        assertThrows(NullPointerException.class, () -> CloudVirtualInventory.validateTitle(null));
    }
}
