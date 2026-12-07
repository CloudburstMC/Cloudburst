package org.cloudburstmc.api.event.block;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.blockentity.SignSide;
import org.cloudburstmc.api.player.Player;

/**
 * Fired when a player finishes editing one side of a sign.
 */
public class SignChangeEvent extends CancellableBlockEvent {

    private final Player player;
    private final String[] lines;
    private final SignSide side;

    public SignChangeEvent(Block block, Player player, String[] lines, SignSide side) {
        super(block);
        this.player = player;
        this.lines = lines.clone();
        this.side = side;
    }

    /**
     * Gets the player who edited the sign.
     *
     * @return the player
     */
    public Player getPlayer() {
        return this.player;
    }

    /**
     * Gets the lines the sign will hold.
     *
     * @return a copy of the lines
     */
    public String[] getLines() {
        return this.lines.clone();
    }

    /**
     * Gets one line the sign will hold.
     *
     * @param index the line, from 0
     * @return the text of the line
     * @throws IndexOutOfBoundsException if there is no such line
     */
    public String getLine(int index) {
        return this.lines[index];
    }

    /**
     * Changes one line the sign will hold.
     *
     * @param index the line, from 0
     * @param line  the new text of the line
     * @throws IndexOutOfBoundsException if there is no such line
     */
    public void setLine(int index, String line) {
        this.lines[index] = line;
    }

    /**
     * Gets the side of the sign the player edited.
     *
     * @return the edited side
     */
    public SignSide getSide() {
        return this.side;
    }
}
