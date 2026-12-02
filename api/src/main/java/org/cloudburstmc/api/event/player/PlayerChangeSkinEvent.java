package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.player.skin.Skin;

public class PlayerChangeSkinEvent extends CancellablePlayerEvent {

    private final Skin skin;

    public PlayerChangeSkinEvent(Player player, Skin skin) {
        super(player);
        this.skin = skin;
    }

    public Skin getSkin() {
        return this.skin;
    }

}
