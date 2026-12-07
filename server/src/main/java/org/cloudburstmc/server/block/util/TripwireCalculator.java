package org.cloudburstmc.server.block.util;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

/**
 * Computes the state of a tripwire hook pair and the wire between them. A hook is attached
 * when an opposing hook faces it through an unbroken line of tripwire, and powered when it is
 * attached and an armed wire in the line is powered.
 *
 * @param hook the type of the hooks
 * @param wire the type of the wire between them
 */
public record TripwireCalculator(BlockType hook, BlockType wire) {

    private static final int WIRE_DISTANCE_MAX = 42;
    private static final int RECHECK_PERIOD = 10;

    /**
     * Recomputes a hook, the hook facing it and the wire between them.
     *
     * @param level            the level
     * @param pos              the hook position
     * @param state            the hook state
     * @param isBeingDestroyed whether the hook is being removed
     * @param canUpdate        whether the hook notifies its neighbors when its state is stored
     * @param wireSource       the distance of the wire that caused the update, or -1
     * @param wireSourceState  the state to assume for that wire, or null
     */
    public void calculateState(Level level, Vector3i pos, BlockState state, boolean isBeingDestroyed, boolean canUpdate,
                                      int wireSource, @Nullable BlockState wireSourceState) {
        Direction direction = state.ensureTrait(BlockTraits.DIRECTION);
        boolean wasAttached = state.ensureTrait(BlockTraits.IS_ATTACHED);
        boolean wasPowered = state.ensureTrait(BlockTraits.IS_POWERED);
        boolean attached = !isBeingDestroyed;
        boolean powered = false;
        int receiverPos = 0;
        BlockState[] wireStates = new BlockState[WIRE_DISTANCE_MAX];

        for (int i = 1; i < WIRE_DISTANCE_MAX; i++) {
            Vector3i testPos = direction.relative(pos, i);
            BlockState wireState = level.getBlockState(testPos);
            if (wireState.getType() == this.hook) {
                if (wireState.ensureTrait(BlockTraits.DIRECTION) == direction.getOpposite()) {
                    receiverPos = i;
                }

                break;
            }

            if (wireState.getType() != this.wire && i != wireSource) {
                wireStates[i] = null;
                attached = false;
            } else {
                if (i == wireSource && wireSourceState != null) {
                    wireState = wireSourceState;
                }

                boolean wireArmed = !wireState.ensureTrait(BlockTraits.IS_DISARMED);
                boolean wirePowered = wireState.ensureTrait(BlockTraits.IS_POWERED);
                powered |= wireArmed && wirePowered;
                wireStates[i] = wireState;
                if (i == wireSource) {
                    level.scheduleUpdate(pos, state.getType(), RECHECK_PERIOD);
                    attached &= wireArmed;
                }
            }
        }

        attached &= receiverPos > 1;
        powered &= attached;
        BlockState newState = this.hook.getDefaultState()
                .withTrait(BlockTraits.IS_ATTACHED, attached)
                .withTrait(BlockTraits.IS_POWERED, powered);
        if (receiverPos > 0) {
            Vector3i testPos = direction.relative(pos, receiverPos);
            if (wasPowered == powered || RedstoneEvents.callBinaryRedstoneChange(level, testPos, powered)) {
                Direction opposite = direction.getOpposite();
                level.setBlockState(testPos, newState.withTrait(BlockTraits.DIRECTION, opposite), BlockUpdateFlags.DEFAULT);
                this.notifyNeighbors(level, testPos, opposite);
                if (level.getBlockState(pos).getType() != this.hook) {
                    this.onRemoved(level, pos, newState);
                    return;
                }

                emitState(level, testPos, newState, attached, powered, wasAttached, wasPowered);
            }
        }

        if (wasPowered == powered || RedstoneEvents.callBinaryRedstoneChange(level, pos, powered)) {
            emitState(level, pos, newState, attached, powered, wasAttached, wasPowered);
            if (!isBeingDestroyed) {
                level.setBlockState(pos, newState.withTrait(BlockTraits.DIRECTION, direction), BlockUpdateFlags.DEFAULT);
                if (canUpdate) {
                    this.notifyNeighbors(level, pos, direction);
                }
            }
        }

        if (wasAttached != attached) {
            for (int i = 1; i < receiverPos; i++) {
                BlockState wireData = wireStates[i];
                if (wireData == null) {
                    continue;
                }

                Vector3i testPos = direction.relative(pos, i);
                BlockState testPosState = level.getBlockState(testPos);
                if (testPosState.getType() == this.wire || testPosState.getType() == this.hook) {
                    level.setBlockState(testPos, wireData.withTrait(BlockTraits.IS_ATTACHED, attached), BlockUpdateFlags.DEFAULT);
                }
            }
        }
    }

    /**
     * Detaches the wire of a removed hook and releases the hook's signal.
     *
     * @param level the level
     * @param pos   the hook position
     * @param state the removed hook state
     */
    public void onRemoved(Level level, Vector3i pos, BlockState state) {
        boolean powered = state.ensureTrait(BlockTraits.IS_POWERED);
        if (state.ensureTrait(BlockTraits.IS_ATTACHED) || powered) {
            this.calculateState(level, pos, state, true, false, -1, null);
        }

        if (powered) {
            this.notifyNeighbors(level, pos, state.ensureTrait(BlockTraits.DIRECTION));
        }
    }

    /**
     * Recomputes the hooks that a wire belongs to.
     *
     * @param level the level
     * @param pos   the wire position
     * @param state the state to assume for the wire
     */
    public void updateSource(Level level, Vector3i pos, BlockState state) {
        for (Direction direction : new Direction[]{Direction.SOUTH, Direction.WEST}) {
            for (int i = 1; i < WIRE_DISTANCE_MAX; i++) {
                Vector3i testPos = direction.relative(pos, i);
                BlockState block = level.getBlockState(testPos);
                if (block.getType() == this.hook) {
                    if (block.ensureTrait(BlockTraits.DIRECTION) == direction.getOpposite()) {
                        this.calculateState(level, testPos, block, false, true, i, state);
                    }

                    break;
                }

                if (block.getType() != this.wire) {
                    break;
                }
            }
        }
    }

    /**
     * Checks whether a wire connects to a neighbor: to wire, and to a hook that faces it.
     *
     * @param state     the neighbor state
     * @param direction the direction from the wire toward the neighbor
     * @return whether the wire connects
     */
    public boolean shouldConnectTo(BlockState state, Direction direction) {
        if (state.getType() == this.hook) {
            return state.ensureTrait(BlockTraits.DIRECTION) == direction.getOpposite();
        }

        return state.getType() == this.wire;
    }

    private void notifyNeighbors(Level level, Vector3i pos, Direction direction) {
        level.updateNeighborsAt(pos, this.hook);
        level.updateNeighborsAt(direction.getOpposite().relative(pos), this.hook);
    }

    private static void emitState(Level level, Vector3i pos, BlockState state, boolean attached, boolean powered, boolean wasAttached, boolean wasPowered) {
        if (!(level instanceof CloudLevel cloudLevel)) {
            return;
        }

        SoundEvent sound;
        GameEvent event;
        if (powered && !wasPowered) {
            sound = SoundEvent.PRESSURE_PLATE_CLICK_ON;
            event = GameEvents.BLOCK_ACTIVATE;
        } else if (!powered && wasPowered) {
            sound = SoundEvent.PRESSURE_PLATE_CLICK_OFF;
            event = GameEvents.BLOCK_DEACTIVATE;
        } else if (attached && !wasAttached) {
            sound = SoundEvent.ATTACH;
            event = GameEvents.BLOCK_ATTACH;
        } else if (!attached && wasAttached) {
            sound = SoundEvent.DETACH;
            event = GameEvents.BLOCK_DETACH;
        } else {
            return;
        }

        cloudLevel.addLevelSoundEvent(pos, sound, BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId());
        cloudLevel.sendGameEvent(null, event, pos);
    }
}
