package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

public class PlayerToggleSprintEvent extends CancellablePlayerEvent {

    protected final boolean isSprinting;

    public PlayerToggleSprintEvent(Player player, boolean isSprinting) {
        super(player);
        this.isSprinting = isSprinting;
    }

    public boolean isSprinting() {
        return this.isSprinting;
    }

}
