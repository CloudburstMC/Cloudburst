package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.inventory.slot.BlockLoomSlotGroup;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.data.BannerPattern;

import java.util.Objects;

/**
 * Called when a player selects a banner pattern at a loom.
 */
public class PlayerLoomPatternSelectEvent extends CancellablePlayerEvent {

    private final BlockLoomSlotGroup loomInventory;
    private BannerPattern.Type patternType;

    public PlayerLoomPatternSelectEvent(Player player, BlockLoomSlotGroup loomInventory, BannerPattern.Type patternType) {
        super(player);
        this.loomInventory = Objects.requireNonNull(loomInventory, "loomInventory");
        this.patternType = Objects.requireNonNull(patternType, "patternType");
    }

    /**
     * Returns the loom inventory where the pattern was selected.
     */
    public BlockLoomSlotGroup getLoomInventory() {
        return this.loomInventory;
    }

    /**
     * Returns the proposed pattern.
     */
    public BannerPattern.Type getPatternType() {
        return this.patternType;
    }

    /**
     * Replaces the proposed pattern.
     */
    public void setPatternType(BannerPattern.Type patternType) {
        this.patternType = Objects.requireNonNull(patternType, "patternType");
    }
}
