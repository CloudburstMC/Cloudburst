package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.player.InputMode;

@UtilityClass
public class InputModeNetworkMapping {

    public static InputMode fromId(int id) {
        return switch (id) {
            case 1 -> InputMode.KEYBOARD_MOUSE;
            case 2 -> InputMode.TOUCH;
            case 3, 5 -> InputMode.CONTROLLER;
            case 4 -> InputMode.VR;
            default -> InputMode.UNKNOWN;
        };
    }
}
