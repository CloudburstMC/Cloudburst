package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

public class PlayerToggleSneakEvent extends CancellablePlayerEvent {

    protected final boolean isSneaking;

    public PlayerToggleSneakEvent(Player player, boolean isSneaking) {
        super(player);
        this.isSneaking = isSneaking;
    }

    public boolean isSneaking() {
        return this.isSneaking;
    }

}
