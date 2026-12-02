package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

public class PlayerToggleCrawlEvent extends CancellablePlayerEvent {

    private final boolean isCrawling;

    public PlayerToggleCrawlEvent(Player player, boolean isCrawling) {
        super(player);
        this.isCrawling = isCrawling;
    }

    public boolean isCrawling() {
        return this.isCrawling;
    }
}
