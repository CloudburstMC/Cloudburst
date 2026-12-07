package org.cloudburstmc.server.event;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.event.block.BlockRedstoneEvent;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.math.vector.Vector3i;

@UtilityClass
public class RedstoneEvents {

    private static final int SIGNAL_MIN = 0;
    private static final int SIGNAL_MAX = 15;

    /**
     * Fires a current change for a block.
     *
     * @param block      the block whose current changes
     * @param oldCurrent the current before the change
     * @param newCurrent the current after the change
     * @return the fired event, whose new current the block applies
     */
    public static BlockRedstoneEvent callRedstoneChange(Block block, int oldCurrent, int newCurrent) {
        BlockRedstoneEvent event = new BlockRedstoneEvent(block, oldCurrent, newCurrent);
        block.getLevel().getServer().getEventManager().fire(event);
        return event;
    }

    /**
     * Fires a current change for the block at a position.
     *
     * @param level      the level of the block
     * @param position   the position of the block
     * @param oldCurrent the current before the change
     * @param newCurrent the current after the change
     * @return the fired event, whose new current the block applies
     */
    public static BlockRedstoneEvent callRedstoneChange(Level level, Vector3i position, int oldCurrent, int newCurrent) {
        return callRedstoneChange(level.getBlock(position), oldCurrent, newCurrent);
    }

    /**
     * Fires a change of a block that is either on or off, from full current to none or back.
     *
     * @param block         the block that turns on or off
     * @param willBePowered whether the block turns on
     * @return whether the change goes ahead, which is when the new current was left unchanged
     */
    public static boolean callBinaryRedstoneChange(Block block, boolean willBePowered) {
        int oldCurrent = willBePowered ? SIGNAL_MIN : SIGNAL_MAX;
        int newCurrent = willBePowered ? SIGNAL_MAX : SIGNAL_MIN;
        return callRedstoneChange(block, oldCurrent, newCurrent).getNewCurrent() == newCurrent;
    }

    /**
     * Fires a change of the block at a position that is either on or off.
     *
     * @param level         the level of the block
     * @param position      the position of the block
     * @param willBePowered whether the block turns on
     * @return whether the change goes ahead
     */
    public static boolean callBinaryRedstoneChange(Level level, Vector3i position, boolean willBePowered) {
        return callBinaryRedstoneChange(level.getBlock(position), willBePowered);
    }
}
