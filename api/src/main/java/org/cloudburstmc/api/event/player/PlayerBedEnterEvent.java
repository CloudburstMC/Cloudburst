package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.bed.BedEnterAction;
import org.cloudburstmc.api.event.EventResult;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Called before applying the default outcome of a player's bed interaction.
 */
public class PlayerBedEnterEvent extends CancellablePlayerEvent {

    private final Block bed;
    private final BedEnterAction enterAction;
    private EventResult useBed = EventResult.DEFAULT;

    /**
     * @param player      the interacting player
     * @param bed         the bed's head block
     * @param enterAction the default outcome
     */
    public PlayerBedEnterEvent(Player player, Block bed, BedEnterAction enterAction) {
        super(player);
        this.bed = Objects.requireNonNull(bed, "bed");
        this.enterAction = Objects.requireNonNull(enterAction, "enterAction");
    }

    /**
     * Returns the bed's head block.
     */
    public Block getBed() {
        return this.bed;
    }

    /**
     * Returns the default outcome before listener overrides.
     */
    public BedEnterAction getEnterAction() {
        return this.enterAction;
    }

    /**
     * Returns the listener override, or {@link EventResult#DENY} when cancelled.
     */
    public EventResult getUseBed() {
        return this.cancellation().isCancelled() ? EventResult.DENY : this.useBed;
    }

    /**
     * Overrides whether sleeping may begin. {@link EventResult#ALLOW} bypasses the reported
     * rules and problems, but does not force a respawn change or bypass player and bed validity checks.
     * {@link EventResult#DEFAULT} restores normal rules. {@link EventResult#DENY} cancels the interaction.
     * ALLOW and DEFAULT clear cancellation.
     *
     * @param result the override
     */
    public void setUseBed(EventResult result) {
        Objects.requireNonNull(result, "result");
        this.useBed = result == EventResult.DENY ? EventResult.DEFAULT : result;

        if (result == EventResult.DENY) {
            this.cancellation().cancel();
        } else {
            this.cancellation().allow();
        }
    }
}
