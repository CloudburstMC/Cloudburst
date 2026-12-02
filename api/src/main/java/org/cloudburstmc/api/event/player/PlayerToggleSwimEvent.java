package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

public class PlayerToggleSwimEvent extends CancellablePlayerEvent {

    private final boolean isSwimming;

    public PlayerToggleSwimEvent(Player player, boolean isSwimming) {
        super(player);
        this.isSwimming = isSwimming;
    }

    public boolean isSwimming() {
        return this.isSwimming;
    }
}
