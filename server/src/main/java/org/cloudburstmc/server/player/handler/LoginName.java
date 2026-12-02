package org.cloudburstmc.server.player.handler;

import lombok.experimental.UtilityClass;

/**
 * Checks whether a player name is allowed at login.
 */
@UtilityClass
public class LoginName {

    public static boolean isAllowed(String name) {
        if (name == null || name.length() < 3 || name.length() > 16
                || name.charAt(0) == ' ' || name.charAt(name.length() - 1) == ' '
                || name.equalsIgnoreCase("console") || name.equalsIgnoreCase("rcon")) {
            return false;
        }

        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            boolean letter = character >= 'A' && character <= 'Z' || character >= 'a' && character <= 'z';
            boolean digit = character >= '0' && character <= '9';
            if (!letter && !digit && character != '_' && character != ' ') {
                return false;
            }
        }

        return true;
    }
}
