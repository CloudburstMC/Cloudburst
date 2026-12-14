package org.cloudburstmc.api.event.player;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.bed.BedEnterAction;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Called when a player cannot start sleeping after a bed interaction.
 * Cancellation suppresses failure messages and destructive effects, not the entry failure itself.
 * It does not undo a respawn point set by the interaction.
 */
public class PlayerBedFailEnterEvent extends CancellablePlayerEvent {

    private final Block bed;
    private final BedEnterAction enterAction;
    private boolean willExplode;
    private @Nullable Component message;

    /**
     * @param player      the interacting player
     * @param bed         the bed's head block
     * @param enterAction the failed default outcome
     * @param willExplode whether the failure would cause an explosion
     */
    public PlayerBedFailEnterEvent(Player player, Block bed, BedEnterAction enterAction, boolean willExplode) {
        super(player);
        this.bed = Objects.requireNonNull(bed, "bed");
        this.enterAction = Objects.requireNonNull(enterAction, "enterAction");
        this.willExplode = willExplode;
        this.message = enterAction.errorMessage();
    }

    /**
     * Returns the bed's head block.
     */
    public Block getBed() {
        return this.bed;
    }

    /**
     * Returns the default outcome that prevented sleeping.
     */
    public BedEnterAction getEnterAction() {
        return this.enterAction;
    }

    /**
     * Returns whether an explosion is enabled for this failure.
     */
    public boolean willExplode() {
        return this.willExplode;
    }

    /**
     * Enables or disables the explosion. Cancellation still prevents it.
     *
     * @param willExplode whether to cause an explosion
     */
    public void setWillExplode(boolean willExplode) {
        this.willExplode = willExplode;
    }

    /**
     * Returns the failure message, or {@code null} for no message.
     */
    public @Nullable Component getMessage() {
        return this.message;
    }

    /**
     * Replaces the failure message.
     *
     * @param message the failure message, or {@code null} to suppress it
     */
    public void setMessage(@Nullable Component message) {
        this.message = message;
    }
}
