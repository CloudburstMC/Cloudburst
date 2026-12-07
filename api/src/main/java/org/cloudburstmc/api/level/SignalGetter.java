package org.cloudburstmc.api.level;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;

/**
 * Reads redstone signals. A signal is read from a source block in a direction that points from
 * the receiver toward the source. Unloaded positions emit no signal and do not conduct.
 */
public interface SignalGetter extends ChunkManager {

    /**
     * The maximum signal strength.
     */
    int MAX_SIGNAL = 15;

    /**
     * Returns the strong signal a block emits toward a receiver. Strong signals pass through
     * conductors.
     *
     * @param position  the source position
     * @param direction the direction from the receiver toward the source
     * @return the signal strength
     */
    default int getDirectSignal(Vector3i position, Direction direction) {
        Block block = this.getLoadedBlock(position);
        return block == null ? 0 : block.requireComponent(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL).execute(block, direction);
    }

    /**
     * Returns the strongest strong signal that a position receives from its neighbors.
     *
     * @param position the receiving position
     * @return the signal strength
     */
    default int getDirectSignalTo(Vector3i position) {
        int result = 0;
        for (Direction direction : Direction.values()) {
            result = Math.max(result, this.getDirectSignal(direction.relative(position), direction));
            if (result >= MAX_SIGNAL) {
                return result;
            }
        }

        return result;
    }

    /**
     * Returns the signal a block emits toward a receiver. A conductor also emits the strong
     * signals it receives.
     *
     * @param position  the source position
     * @param direction the direction from the receiver toward the source
     * @return the signal strength
     */
    default int getSignal(Vector3i position, Direction direction) {
        Block block = this.getLoadedBlock(position);
        if (block == null) {
            return 0;
        }

        int signal = block.requireComponent(BlockComponents.GET_REDSTONE_SIGNAL).execute(block, direction);
        return this.isRedstoneConductor(block) ? Math.max(signal, this.getDirectSignalTo(position)) : signal;
    }

    /**
     * Checks whether a block emits a signal toward a receiver.
     *
     * @param position  the source position
     * @param direction the direction from the receiver toward the source
     * @return whether the signal is above zero
     */
    default boolean hasSignal(Vector3i position, Direction direction) {
        return this.getSignal(position, direction) > 0;
    }

    /**
     * Checks whether any neighbor emits a signal toward a position.
     *
     * @param position the receiving position
     * @return whether a signal is received
     */
    default boolean hasNeighborSignal(Vector3i position) {
        for (Direction direction : Direction.values()) {
            if (this.getSignal(direction.relative(position), direction) > 0) {
                return true;
            }
        }

        return false;
    }

    /**
     * Returns the strongest signal that a position receives from its neighbors.
     *
     * @param position the receiving position
     * @return the signal strength
     */
    default int getBestNeighborSignal(Vector3i position) {
        int best = 0;
        for (Direction direction : Direction.values()) {
            int signal = this.getSignal(direction.relative(position), direction);
            if (signal >= MAX_SIGNAL) {
                return MAX_SIGNAL;
            }

            best = Math.max(best, signal);
        }

        return best;
    }

    /**
     * Returns the signal a diode reads from its side.
     *
     * @param position    the side position
     * @param direction   the direction from the diode toward the side
     * @param onlyDiodes  whether only diodes count as side inputs
     * @return the signal strength
     */
    default int getControlInputSignal(Vector3i position, Direction direction, boolean onlyDiodes) {
        Block block = this.getLoadedBlock(position);
        if (block == null) {
            return 0;
        }

        if (onlyDiodes) {
            return block.requireComponent(BlockComponents.IS_DIODE) ? this.getDirectSignal(position, direction) : 0;
        }

        return block.requireComponent(BlockComponents.GET_CONTROL_INPUT_SIGNAL).execute(block, direction);
    }

    /**
     * Checks whether a block conducts strong signals to its neighbors.
     *
     * @param block the block
     * @return whether the block conducts
     */
    default boolean isRedstoneConductor(Block block) {
        return block.requireComponent(BlockComponents.CONDUCTS_REDSTONE).execute(block.getState());
    }

    /**
     * Checks whether a block emits redstone signals.
     *
     * @param block the block
     * @return whether the block is a signal source
     */
    default boolean isSignalSource(Block block) {
        return block.requireComponent(BlockComponents.IS_SIGNAL_SOURCE).execute(block.getState());
    }
}
