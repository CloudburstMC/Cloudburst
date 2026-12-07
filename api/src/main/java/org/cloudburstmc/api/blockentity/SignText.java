package org.cloudburstmc.api.blockentity;

import lombok.With;

import java.util.Objects;

/**
 * The text and style of one side of a sign.
 *
 * @param text              the text, with lines separated by {@code \n}
 * @param owner             the XUID of the player who last wrote the text, or an empty string
 * @param color             the text color as ARGB
 * @param ignoreLighting    whether the text ignores the light level around the sign
 * @param hideGlowOutline   whether the glow outline around the text is hidden
 * @param persistFormatting whether formatting codes in the text are kept
 */
@With
public record SignText(String text, String owner, int color, boolean ignoreLighting, boolean hideGlowOutline, boolean persistFormatting) {

    /**
     * Blank black text, as a newly placed sign shows on both sides.
     */
    public static final SignText EMPTY = new SignText("", "", 0xFF000000, false, false, true);

    /**
     * Returns the text split into its lines.
     *
     * @return the lines, at least one
     */
    public String[] lines() {
        return this.text.split("\n", -1);
    }

    /**
     * Returns a copy with the given lines joined as the text.
     *
     * @param lines the lines
     * @return the copy
     */
    public SignText withLines(String... lines) {
        Objects.requireNonNull(lines, "lines");
        return this.withText(String.join("\n", lines));
    }
}
