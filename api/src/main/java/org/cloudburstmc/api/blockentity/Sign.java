package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.player.Player;

/**
 * A standing, wall or hanging sign with text on its front and back.
 */
public interface Sign extends BlockEntity {

    /**
     * Returns the text on one side of the sign.
     *
     * @param front whether to read the front instead of the back
     * @return the text on that side
     */
    SignText getText(boolean front);

    /**
     * Replaces the text on one side of the sign.
     *
     * @param front whether to write the front instead of the back
     * @param text  the new text
     */
    void setText(boolean front, SignText text);

    /**
     * Returns whether the sign is waxed. Players cannot edit a waxed sign.
     *
     * @return whether the sign is waxed
     */
    boolean isWaxed();

    /**
     * Sets whether the sign is waxed.
     *
     * @param waxed whether the sign is waxed
     */
    void setWaxed(boolean waxed);

    /**
     * Opens the text editor for a player and lets only that player change the edited side
     * until the edit ends.
     *
     * @param player the player who edits the sign
     * @param front  whether to edit the front instead of the back
     */
    void openEditor(Player player, boolean front);
}
