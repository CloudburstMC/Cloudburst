package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.player.Player;

public abstract class PlayerEvent extends Event {

    private final Player player;

    public PlayerEvent(Player player) {
        this.player = player;
    }

    public Player getPlayer() {
        return player;
    }
}
