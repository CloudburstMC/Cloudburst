package org.cloudburstmc.api.event.player;

import org.cloudburstmc.api.player.Player;

public class PlayerAnimationEvent extends CancellablePlayerEvent {

    private final PlayerAnimationType animationType;

    public PlayerAnimationEvent(Player player) {
        this(player, PlayerAnimationType.SWING_ARM);
    }

    public PlayerAnimationEvent(Player player, PlayerAnimationType animation) {
        super(player);
        this.animationType = animation;
    }

    public PlayerAnimationType getAnimationType() {
        return this.animationType;
    }
}
