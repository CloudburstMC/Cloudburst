package org.cloudburstmc.server.player.handler;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LoginNameTest {

    @Test
    void permitsOnlyAsciiLettersDigitsUnderscoresAndInternalSpaces() {
        for (char character = 0; character < 128; character++) {
            boolean allowed = character >= 'a' && character <= 'z'
                    || character >= 'A' && character <= 'Z'
                    || character >= '0' && character <= '9'
                    || character == '_' || character == ' ';
            assertEquals(allowed, LoginName.isAllowed("a" + character + "b"), "character " + (int) character);
        }

        for (String name : List.of("aéb", "aİb", "a１b", "a\u00a0b", "a😀b")) {
            assertFalse(LoginName.isAllowed(name), name);
        }
    }

    @Test
    void keepsLengthAndBoundaryRulesWithoutNormalizingTheIdentity() {
        assertTrue(LoginName.isAllowed("abc"));
        assertTrue(LoginName.isAllowed("a12345678901234b"));
        for (String name : List.of("", "ab", "a123456789012345b", " abc", "abc ", " abc ", "a\nb")) {
            assertFalse(LoginName.isAllowed(name), name);
        }

        assertFalse(LoginName.isAllowed(null));
    }

    @Test
    void rejectsReservedConsoleNamesInEveryAsciiCase() {
        assertFalse(LoginName.isAllowed("rcon"));
        assertFalse(LoginName.isAllowed("RCON"));
        assertFalse(LoginName.isAllowed("Console"));
        assertFalse(LoginName.isAllowed("cOnSoLe"));
        assertTrue(LoginName.isAllowed("rcon1"));
        assertTrue(LoginName.isAllowed("console_"));
    }
}
