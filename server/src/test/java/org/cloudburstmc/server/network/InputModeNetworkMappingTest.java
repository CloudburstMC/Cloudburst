package org.cloudburstmc.server.network;

import org.cloudburstmc.api.player.InputMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InputModeNetworkMappingTest {

    @ParameterizedTest
    @CsvSource({"1, KEYBOARD_MOUSE", "2, TOUCH", "3, CONTROLLER", "4, VR", "5, CONTROLLER"})
    void mapsReportedInputModesToTheirPublicCategories(int id, InputMode expected) {
        assertEquals(expected, InputModeNetworkMapping.fromId(id));
    }

    @ParameterizedTest
    @CsvSource({"-2147483648", "-1", "0", "6", "2147483647"})
    void unknownInputModesDoNotDependOnEnumArrayBounds(int id) {
        assertEquals(InputMode.UNKNOWN, InputModeNetworkMapping.fromId(id));
    }
}
